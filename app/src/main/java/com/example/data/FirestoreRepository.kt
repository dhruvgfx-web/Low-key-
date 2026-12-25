package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.AudioPreset
import com.example.model.AuraTemplateId
import com.example.model.CloudPlaylist
import com.example.model.CloudTrack
import com.example.model.ListeningLog
import com.example.model.LyricsCacheEntry
import com.example.model.PlayerSkinId
import com.example.model.PlaylistSource
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FirestoreRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync your Lowkey cloud library.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun sanitizeDocId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .trim('_')
            .take(120)
        return if (cleaned.isBlank()) "doc_${System.currentTimeMillis()}" else cleaned
    }

    private fun <T> Flow<T>.handleFirestoreErrors(op: OperationType, path: String, uid: String): Flow<T> =
        catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val toLog = fsError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap ->
                    snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String,
        photoUrl: String
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid)
            docPath = docRef.path
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val safeName = displayName.trim().ifBlank { "Lowkey Listener" }.take(80)
                val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to email.trim().take(160),
                    "photoUrl" to photoUrl.trim().take(1024),
                    "templateId" to AuraTemplateId.AURA.name,
                    "playerSkinId" to PlayerSkinId.GLASS.name,
                    "blurIntensity" to 0.72,
                    "cornerRadiusDp" to 22L,
                    "glowEnabled" to true,
                    "lyricScale" to 1.0,
                    "spotifyConnected" to false,
                    "spotifyDisplayName" to "",
                    "lastFmUsername" to "",
                    "discordStatusText" to "Vibing on Lowkey",
                    "dailyStreak" to 1L,
                    "lastPlayedDate" to today,
                    "totalMinutesListened" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(updates: Map<String, Any>): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid)
            docPath = docRef.path
            val allowed = setOf(
                "displayName", "templateId", "playerSkinId",
                "blurIntensity", "cornerRadiusDp", "glowEnabled", "lyricScale",
                "spotifyConnected", "spotifyDisplayName", "lastFmUsername",
                "discordStatusText", "dailyStreak", "lastPlayedDate", "totalMinutesListened"
            )
            val clean = updates.filterKeys { it in allowed }.toMutableMap()
            clean["updatedAt"] = FieldValue.serverTimestamp()
            docRef.update(clean).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeTracks(uid: String): Flow<List<CloudTrack>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/tracks"
        emitAll(
            userDoc(uid).collection("tracks")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CloudTrack::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .handleFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun upsertTrack(track: CloudTrack): Result<String> {
        var docPath = "users/unknown/tracks"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(
                track.id.ifBlank { "${track.source}_${track.externalId.ifBlank { track.title }}_${track.artist}" }
            )
            val docRef = userDoc(uid).collection("tracks").document(docId)
            docPath = docRef.path
            val existing = docRef.get().await()
            val safeTitle = track.title.trim().ifBlank { "Untitled Track" }.take(200)
            val safeArtist = track.artist.trim().ifBlank { "Unknown Artist" }.take(160)
            val safeStream = track.streamOrUri.trim().ifBlank { "local://missing" }.take(2048)

            if (existing.exists()) {
                val updateMap = mapOf(
                    "title" to safeTitle,
                    "artist" to safeArtist,
                    "album" to track.album.take(200),
                    "genre" to track.genre.take(80),
                    "durationMs" to track.durationMs.coerceIn(0L, 86400000L),
                    "streamOrUri" to safeStream,
                    "artworkUrl" to track.artworkUrl.take(2048),
                    "favorite" to track.favorite,
                    "playCount" to track.playCount.coerceIn(0L, 10000000L),
                    "localFolderLabel" to track.localFolderLabel.take(120),
                    "cloudSyncStatus" to track.cloudSyncStatus,
                    "externalId" to track.externalId.take(160),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updateMap).await()
            } else {
                val createMap = mapOf(
                    "userId" to uid,
                    "title" to safeTitle,
                    "artist" to safeArtist,
                    "album" to track.album.take(200),
                    "genre" to track.genre.take(80),
                    "durationMs" to track.durationMs.coerceIn(0L, 86400000L),
                    "source" to track.source,
                    "streamOrUri" to safeStream,
                    "artworkUrl" to track.artworkUrl.take(2048),
                    "favorite" to track.favorite,
                    "playCount" to track.playCount.coerceIn(0L, 10000000L),
                    "localFolderLabel" to track.localFolderLabel.take(120),
                    "cloudSyncStatus" to track.cloudSyncStatus,
                    "externalId" to track.externalId.take(160),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createMap).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleTrackFavorite(track: CloudTrack, favorite: Boolean): Result<Unit> {
        val docId = sanitizeDocId(track.id.ifBlank { "${track.source}_${track.externalId.ifBlank { track.title }}_${track.artist}" })
        return if (track.id.isBlank()) {
            upsertTrack(track.copy(id = docId, favorite = favorite)).map { Unit }
        } else {
            var docPath = "users/unknown/tracks/$docId"
            try {
                val uid = requireUserId()
                val docRef = userDoc(uid).collection("tracks").document(docId)
                docPath = docRef.path
                val snap = docRef.get().await()
                if (snap.exists()) {
                    docRef.update(
                        mapOf(
                            "favorite" to favorite,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    Result.success(Unit)
                } else {
                    upsertTrack(track.copy(id = docId, favorite = favorite)).map { Unit }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
                Result.failure(e)
            }
        }
    }

    suspend fun deleteTrack(trackId: String): Result<Unit> {
        var docPath = "users/unknown/tracks/$trackId"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("tracks").document(sanitizeDocId(trackId))
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observePlaylists(uid: String): Flow<List<CloudPlaylist>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/playlists"
        emitAll(
            userDoc(uid).collection("playlists")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CloudPlaylist::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .handleFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun createPlaylist(
        name: String,
        description: String,
        source: PlaylistSource,
        trackIds: List<String>,
        moodTag: String = "",
        coverUrl: String = ""
    ): Result<String> {
        var docPath = "users/unknown/playlists"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("playlists").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to name.trim().ifBlank { "Untitled Mix" }.take(100),
                "description" to description.trim().take(400),
                "coverUrl" to coverUrl.trim().take(2048),
                "source" to source.name,
                "trackIds" to trackIds.distinct().take(500),
                "moodTag" to moodTag.trim().take(60),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addTrackToPlaylist(playlist: CloudPlaylist, trackId: String): Result<Unit> {
        var docPath = "users/unknown/playlists/${playlist.id}"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("playlists").document(playlist.id)
            docPath = docRef.path
            val next = (playlist.trackIds + trackId).distinct().take(500)
            docRef.update(
                mapOf(
                    "trackIds" to next,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePlaylist(playlistId: String): Result<Unit> {
        var docPath = "users/unknown/playlists/$playlistId"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("playlists").document(playlistId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeAudioPresets(uid: String): Flow<List<AudioPreset>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/audioPresets"
        emitAll(
            userDoc(uid).collection("audioPresets")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AudioPreset::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .handleFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun saveAudioPreset(preset: AudioPreset): Result<String> {
        var docPath = "users/unknown/audioPresets"
        return try {
            val uid = requireUserId()
            val docRef = if (preset.id.isNotBlank()) {
                userDoc(uid).collection("audioPresets").document(sanitizeDocId(preset.id))
            } else {
                userDoc(uid).collection("audioPresets").document()
            }
            docPath = docRef.path
            val safeBands = preset.bandLevelsMb.ifEmpty { listOf(0L, 0L, 0L, 0L, 0L) }.take(10)
            val payload = mapOf(
                "userId" to uid,
                "name" to preset.name.trim().ifBlank { "Custom EQ" }.take(80),
                "bandLevelsMb" to safeBands,
                "bassBoostStrength" to preset.bassBoostStrength.coerceIn(0L, 1000L),
                "virtualizerStrength" to preset.virtualizerStrength.coerceIn(0L, 1000L),
                "playbackSpeed" to preset.playbackSpeed.coerceIn(0.5, 2.0),
                "playbackPitch" to preset.playbackPitch.coerceIn(0.5, 2.0),
                "spatial8dEnabled" to preset.spatial8dEnabled,
                "crossfadeSec" to preset.crossfadeSec.coerceIn(0L, 15L),
                "vinylCrackleEnabled" to preset.vinylCrackleEnabled,
                "headphoneProfile" to preset.headphoneProfile.take(60),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeListeningLogs(uid: String): Flow<List<ListeningLog>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/listeningLogs"
        emitAll(
            userDoc(uid).collection("listeningLogs")
                .orderBy("playedAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ListeningLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun recordListeningEvent(track: CloudTrack, durationPlayedMs: Long): Result<Unit> {
        var docPath = "users/unknown/listeningLogs"
        return try {
            val uid = requireUserId()
            val logRef = userDoc(uid).collection("listeningLogs").document()
            docPath = logRef.path
            logRef.set(
                mapOf(
                    "userId" to uid,
                    "trackId" to (track.id.ifBlank { track.externalId.ifBlank { track.title } }).take(160),
                    "title" to track.title.ifBlank { "Track" }.take(200),
                    "artist" to track.artist.ifBlank { "Artist" }.take(160),
                    "genre" to track.genre.take(80),
                    "durationPlayedMs" to durationPlayedMs.coerceIn(0L, 86400000L),
                    "playedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val minutesAdd = (durationPlayedMs / 60000L).coerceAtLeast(1L)
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            userDoc(uid).update(
                mapOf(
                    "lastPlayedDate" to today,
                    "totalMinutesListened" to FieldValue.increment(minutesAdd),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun getCachedLyrics(trackKey: String): LyricsCacheEntry? {
        return try {
            val uid = requireUserId()
            val snap = userDoc(uid).collection("lyricsCache")
                .document(sanitizeDocId(trackKey))
                .get()
                .await()
            snap.toObject(LyricsCacheEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/lyricsCache/$trackKey")
            null
        }
    }

    suspend fun saveCachedLyrics(
        trackKey: String,
        syncedLrc: String,
        plainText: String,
        translationLang: String = "",
        translatedText: String = ""
    ): Result<Unit> {
        var docPath = "users/unknown/lyricsCache/$trackKey"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("lyricsCache").document(sanitizeDocId(trackKey))
            docPath = docRef.path
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "syncedLrc" to syncedLrc.take(120000),
                        "plainText" to plainText.take(60000),
                        "translationLang" to translationLang.take(40),
                        "translatedText" to translatedText.take(60000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "syncedLrc" to syncedLrc.take(120000),
                        "plainText" to plainText.take(60000),
                        "translationLang" to translationLang.take(40),
                        "translatedText" to translatedText.take(60000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
