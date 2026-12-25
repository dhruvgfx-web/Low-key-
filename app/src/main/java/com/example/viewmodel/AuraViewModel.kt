package com.example.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.unwrapFirestoreMessage
import com.example.data.AiMoodDjService
import com.example.data.AudiusApi
import com.example.data.FirestoreRepository
import com.example.data.IntegrationsHelper
import com.example.data.LocalFolderScanner
import com.example.data.LrcLibApi
import com.example.data.SpotifyAuthManager
import com.example.media.PlaybackController
import com.example.media.PlaybackUiState
import com.example.model.AiMoodPlaylistResult
import com.example.model.AudioPreset
import com.example.model.AuraTemplateId
import com.example.model.CloudPlaylist
import com.example.model.CloudSyncStatus
import com.example.model.CloudTrack
import com.example.model.ListeningLog
import com.example.model.LyricLine
import com.example.model.PlayerSkinId
import com.example.model.PlaylistSource
import com.example.model.TrackSource
import com.example.model.UiState
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StudioToast(val message: String, val isError: Boolean = false)

class AuraViewModel(
    application: Application,
    val userId: String,
    val isGuest: Boolean = false
) : AndroidViewModel(application) {

    private val guestPrefs = application.getSharedPreferences("lowkey_guest_prefs", android.content.Context.MODE_PRIVATE)
    private val repo = FirestoreRepository(application)
    val audiusApi = AudiusApi()
    private val lrcLibApi = LrcLibApi()
    val spotifyManager = SpotifyAuthManager(application)
    val integrations = IntegrationsHelper()
    private val folderScanner = LocalFolderScanner(application)
    private val aiDjService = AiMoodDjService()

    val playbackController = PlaybackController(
        context = application,
        onTrackStarted = { track ->
            fetchLyricsForTrack(track)
        },
        onTrackCompletedLog = { track, playedMs ->
            if (isGuest) {
                val minsAdded = (playedMs / 60_000L).coerceAtLeast(1L)
                val log = ListeningLog(
                    id = "guest_log_${System.currentTimeMillis()}",
                    userId = userId,
                    trackId = track.id.ifBlank { track.externalId },
                    title = track.title,
                    artist = track.artist,
                    genre = track.genre,
                    durationPlayedMs = playedMs
                )
                _listeningLogs.update { (listOf(log) + it).take(60) }
                _profile.update { it.copy(totalMinutesListened = it.totalMinutesListened + minsAdded) }
            } else {
                viewModelScope.launch {
                    repo.recordListeningEvent(track, playedMs)
                }
            }
        }
    )

    val playback: StateFlow<PlaybackUiState> = playbackController.state

    private val _profile = MutableStateFlow(
        if (isGuest) {
            UserProfile(
                userId = userId,
                displayName = "Guest Listener",
                email = "Guest Mode • Local Only",
                templateId = guestPrefs.getString("templateId", AuraTemplateId.AURA.name) ?: AuraTemplateId.AURA.name,
                playerSkinId = guestPrefs.getString("playerSkinId", PlayerSkinId.GLASS.name) ?: PlayerSkinId.GLASS.name,
                blurIntensity = guestPrefs.getFloat("blurIntensity", 0.72f).toDouble(),
                cornerRadiusDp = guestPrefs.getInt("cornerRadiusDp", 22).toLong(),
                glowEnabled = guestPrefs.getBoolean("glowEnabled", true),
                lyricScale = guestPrefs.getFloat("lyricScale", 1.0f).toDouble(),
                dailyStreak = 1L
            )
        } else {
            UserProfile(userId = userId)
        }
    )
    val profile: StateFlow<UserProfile> = _profile.asStateFlow()

    private val _cloudTracks = MutableStateFlow<List<CloudTrack>>(emptyList())
    val cloudTracks: StateFlow<List<CloudTrack>> = _cloudTracks.asStateFlow()

    private val _playlists = MutableStateFlow<List<CloudPlaylist>>(emptyList())
    val playlists: StateFlow<List<CloudPlaylist>> = _playlists.asStateFlow()

    private val _audioPresets = MutableStateFlow<List<AudioPreset>>(emptyList())
    val audioPresets: StateFlow<List<AudioPreset>> = _audioPresets.asStateFlow()

    private val _listeningLogs = MutableStateFlow<List<ListeningLog>>(emptyList())
    val listeningLogs: StateFlow<List<ListeningLog>> = _listeningLogs.asStateFlow()

    private val _trendingState = MutableStateFlow<UiState<List<CloudTrack>>>(UiState.Loading)
    val trendingState: StateFlow<UiState<List<CloudTrack>>> = _trendingState.asStateFlow()

    private val _selectedGenre = MutableStateFlow("All")
    val selectedGenre: StateFlow<String> = _selectedGenre.asStateFlow()

    private val _searchState = MutableStateFlow<UiState<List<CloudTrack>>>(UiState.Idle)
    val searchState: StateFlow<UiState<List<CloudTrack>>> = _searchState.asStateFlow()

    private val _lyricsStatus = MutableStateFlow<UiState<List<LyricLine>>>(UiState.Idle)
    val lyricsStatus: StateFlow<UiState<List<LyricLine>>> = _lyricsStatus.asStateFlow()

    private val _aiTranslationState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val aiTranslationState: StateFlow<UiState<String>> = _aiTranslationState.asStateFlow()

    private val _aiMoodState = MutableStateFlow<UiState<Pair<AiMoodPlaylistResult, List<CloudTrack>>>>(UiState.Idle)
    val aiMoodState: StateFlow<UiState<Pair<AiMoodPlaylistResult, List<CloudTrack>>>> = _aiMoodState.asStateFlow()

    private val _weeklyRecapState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val weeklyRecapState: StateFlow<UiState<String>> = _weeklyRecapState.asStateFlow()

    private val _isScanningFolder = MutableStateFlow(false)
    val isScanningFolder: StateFlow<Boolean> = _isScanningFolder.asStateFlow()

    private val _isSyncingSpotify = MutableStateFlow(false)
    val isSyncingSpotify: StateFlow<Boolean> = _isSyncingSpotify.asStateFlow()

    private val _toast = MutableStateFlow<StudioToast?>(null)
    val toast: StateFlow<StudioToast?> = _toast.asStateFlow()

    private var lyricsJob: Job? = null

    init {
        if (!isGuest && userId.isNotBlank()) {
            bootstrapUserAndObservers()
        }
        loadTrending("All")
    }

    private fun bootstrapUserAndObservers() {
        val currentUser = Firebase.auth.currentUser
        viewModelScope.launch {
            repo.ensureUserProfile(
                displayName = currentUser?.displayName.orEmpty().ifBlank { "Lowkey Listener" },
                email = currentUser?.email.orEmpty(),
                photoUrl = currentUser?.photoUrl?.toString().orEmpty()
            )
        }
        viewModelScope.launch {
            repo.observeProfile(userId)
                .catch { e -> handleStreamError("profile", e) }
                .collect { p -> if (p != null) _profile.value = p }
        }
        viewModelScope.launch {
            repo.observeTracks(userId)
                .catch { e -> handleStreamError("tracks", e) }
                .collect { _cloudTracks.value = it }
        }
        viewModelScope.launch {
            repo.observePlaylists(userId)
                .catch { e -> handleStreamError("playlists", e) }
                .collect { _playlists.value = it }
        }
        viewModelScope.launch {
            repo.observeAudioPresets(userId)
                .catch { e -> handleStreamError("audioPresets", e) }
                .collect { list ->
                    _audioPresets.value = list
                    list.firstOrNull()?.let { playbackController.updateAudioPreset(it) }
                }
        }
        viewModelScope.launch {
            repo.observeListeningLogs(userId)
                .catch { e -> handleStreamError("listeningLogs", e) }
                .collect { _listeningLogs.value = it }
        }
    }

    private fun handleStreamError(label: String, error: Throwable) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        Log.e("AuraViewModel", "Stream error ($label)", fsError ?: error)
        if (!isGuest && Firebase.auth.currentUser?.uid == userId) {
            emitToast(error.unwrapFirestoreMessage("Cloud sync error on $label"), isError = true)
        }
    }

    fun emitToast(message: String, isError: Boolean = false) {
        _toast.value = StudioToast(message, isError)
    }

    fun consumeToast() {
        _toast.value = null
    }

    fun loadTrending(genre: String) {
        _selectedGenre.value = genre
        _trendingState.value = UiState.Loading
        viewModelScope.launch {
            audiusApi.getTrendingTracks(genre = genre, limit = 20)
                .onSuccess { tracks -> _trendingState.value = UiState.Success(tracks) }
                .onFailure { e ->
                    _trendingState.value = UiState.Error(e.message ?: "Failed to reach Audius streaming API.")
                }
        }
    }

    fun searchMusic(query: String) {
        if (query.isBlank()) {
            _searchState.value = UiState.Idle
            return
        }
        _searchState.value = UiState.Loading
        viewModelScope.launch {
            audiusApi.searchTracks(query, limit = 24)
                .onSuccess { tracks -> _searchState.value = UiState.Success(tracks) }
                .onFailure { e ->
                    _searchState.value = UiState.Error(e.message ?: "Search failed.")
                }
        }
    }

    fun playTrack(track: CloudTrack, queue: List<CloudTrack> = emptyList()) {
        // Free-tier Spotify auto-match: if no Spotify Premium / direct preview stream exists,
        // automatically resolve and play a free full-length track from Audius.
        if (track.streamOrUri.startsWith("https://open.spotify.com/")) {
            emitToast("Matching free stream for \"${track.title}\"…")
            viewModelScope.launch {
                val matched = audiusApi.searchTracks("${track.title} ${track.artist}", limit = 1)
                    .getOrNull()?.firstOrNull()
                if (matched != null) {
                    val playable = track.copy(
                        streamOrUri = matched.streamOrUri,
                        artworkUrl = track.artworkUrl.ifBlank { matched.artworkUrl },
                        durationMs = if (track.durationMs > 0L) track.durationMs else matched.durationMs,
                        cloudSyncStatus = CloudSyncStatus.SYNCED.name
                    )
                    playbackController.playTrack(playable, queue)
                    if (isGuest) upsertGuestTrack(playable) else repo.upsertTrack(playable)
                    emitToast("Playing free matched stream on Lowkey")
                } else {
                    emitToast("No free stream match found yet — try searching Discover", isError = true)
                    playbackController.playTrack(track, queue)
                }
            }
            return
        }
        playbackController.playTrack(track, queue)
        // Save recently played track reference to cloud catalog (or in-memory in Guest Mode)
        if (track.source != TrackSource.LOCAL.name) {
            if (isGuest) {
                upsertGuestTrack(track.copy(playCount = track.playCount + 1))
            } else {
                viewModelScope.launch {
                    repo.upsertTrack(track.copy(playCount = track.playCount + 1))
                }
            }
        }
    }

    private fun upsertGuestTrack(track: CloudTrack): String {
        val key = track.id.ifBlank { track.externalId.ifBlank { "guest_${track.streamOrUri.hashCode()}" } }
        val normalized = track.copy(id = key, userId = userId, cloudSyncStatus = CloudSyncStatus.METADATA_ONLY.name)
        _cloudTracks.update { list ->
            val idx = list.indexOfFirst { it.id == key || it.streamOrUri == normalized.streamOrUri }
            if (idx >= 0) {
                list.toMutableList().also { it[idx] = normalized.copy(favorite = list[idx].favorite || normalized.favorite) }
            } else {
                listOf(normalized) + list
            }
        }
        return key
    }

    fun toggleFavorite(track: CloudTrack) {
        val nextFav = !track.favorite
        if (isGuest) {
            val key = track.id.ifBlank { track.externalId.ifBlank { "guest_${track.streamOrUri.hashCode()}" } }
            _cloudTracks.update { list ->
                val idx = list.indexOfFirst { it.id == key || it.streamOrUri == track.streamOrUri }
                if (idx >= 0) {
                    list.toMutableList().also { it[idx] = it[idx].copy(favorite = nextFav) }
                } else {
                    listOf(track.copy(id = key, userId = userId, favorite = nextFav)) + list
                }
            }
            emitToast(if (nextFav) "Liked locally in Guest Mode" else "Removed from Favorites")
            return
        }
        viewModelScope.launch {
            repo.toggleTrackFavorite(track, nextFav)
                .onSuccess {
                    emitToast(if (nextFav) "Added to Cloud Favorites" else "Removed from Favorites")
                }
                .onFailure { e ->
                    emitToast(e.message ?: "Could not update favorite", isError = true)
                }
        }
    }

    fun setTemplate(templateId: AuraTemplateId) {
        _profile.update { it.copy(templateId = templateId.name) }
        if (isGuest) {
            guestPrefs.edit().putString("templateId", templateId.name).apply()
            return
        }
        viewModelScope.launch {
            repo.updateProfilePreferences(mapOf("templateId" to templateId.name))
                .onFailure { e -> emitToast(e.message ?: "Could not save theme", isError = true) }
        }
    }

    fun setPlayerSkin(skinId: PlayerSkinId) {
        _profile.update { it.copy(playerSkinId = skinId.name) }
        if (isGuest) {
            guestPrefs.edit().putString("playerSkinId", skinId.name).apply()
            return
        }
        viewModelScope.launch {
            repo.updateProfilePreferences(mapOf("playerSkinId" to skinId.name))
                .onFailure { e -> emitToast(e.message ?: "Could not save skin", isError = true) }
        }
    }

    fun updateVisualTweaks(
        blurIntensity: Float = _profile.value.blurIntensity.toFloat(),
        cornerRadiusDp: Int = _profile.value.cornerRadiusDp.toInt(),
        glowEnabled: Boolean = _profile.value.glowEnabled,
        lyricScale: Float = _profile.value.lyricScale.toFloat()
    ) {
        _profile.update {
            it.copy(
                blurIntensity = blurIntensity.toDouble(),
                cornerRadiusDp = cornerRadiusDp.toLong(),
                glowEnabled = glowEnabled,
                lyricScale = lyricScale.toDouble()
            )
        }
        if (isGuest) {
            guestPrefs.edit()
                .putFloat("blurIntensity", blurIntensity)
                .putInt("cornerRadiusDp", cornerRadiusDp)
                .putBoolean("glowEnabled", glowEnabled)
                .putFloat("lyricScale", lyricScale)
                .apply()
            return
        }
        viewModelScope.launch {
            repo.updateProfilePreferences(
                mapOf(
                    "blurIntensity" to blurIntensity.toDouble(),
                    "cornerRadiusDp" to cornerRadiusDp.toLong(),
                    "glowEnabled" to glowEnabled,
                    "lyricScale" to lyricScale.toDouble()
                )
            )
        }
    }

    fun saveAudioPreset(preset: AudioPreset) {
        playbackController.updateAudioPreset(preset)
        if (isGuest) {
            _audioPresets.update { listOf(preset) + it.filterNot { p -> p.name == preset.name } }
            emitToast("Audio Lab preset applied locally")
            return
        }
        viewModelScope.launch {
            repo.saveAudioPreset(preset)
                .onSuccess { emitToast("Audio Lab preset synced to cloud") }
                .onFailure { e -> emitToast(e.message ?: "Could not save preset", isError = true) }
        }
    }

    fun createPlaylist(name: String, description: String, initialTrackIds: List<String> = emptyList()) {
        if (isGuest) {
            val pl = CloudPlaylist(
                id = "guest_pl_${System.currentTimeMillis()}",
                userId = userId,
                name = name,
                description = description,
                source = PlaylistSource.CUSTOM.name,
                trackIds = initialTrackIds
            )
            _playlists.update { listOf(pl) + it }
            emitToast("Created \"$name\" locally")
            return
        }
        viewModelScope.launch {
            repo.createPlaylist(
                name = name,
                description = description,
                source = PlaylistSource.CUSTOM,
                trackIds = initialTrackIds
            ).onSuccess {
                emitToast("Created playlist \"$name\"")
            }.onFailure { e ->
                emitToast(e.message ?: "Failed to create playlist", isError = true)
            }
        }
    }

    fun addTrackToPlaylist(playlist: CloudPlaylist, track: CloudTrack) {
        if (isGuest) {
            val savedId = upsertGuestTrack(track)
            _playlists.update { list ->
                list.map { if (it.id == playlist.id) it.copy(trackIds = (it.trackIds + savedId).distinct()) else it }
            }
            emitToast("Added to ${playlist.name}")
            return
        }
        viewModelScope.launch {
            val savedId = repo.upsertTrack(track).getOrElse {
                emitToast(it.message ?: "Failed to index track", isError = true)
                return@launch
            }
            repo.addTrackToPlaylist(playlist, savedId)
                .onSuccess { emitToast("Added to ${playlist.name}") }
                .onFailure { e -> emitToast(e.message ?: "Failed to add track", isError = true) }
        }
    }

    fun deletePlaylist(playlistId: String) {
        if (isGuest) {
            _playlists.update { list -> list.filterNot { it.id == playlistId } }
            emitToast("Playlist deleted")
            return
        }
        viewModelScope.launch {
            repo.deletePlaylist(playlistId)
                .onSuccess { emitToast("Playlist deleted") }
                .onFailure { e -> emitToast(e.message ?: "Delete failed", isError = true) }
        }
    }

    fun connectMusicFolder(treeUri: Uri) {
        if (_isScanningFolder.value) return
        _isScanningFolder.value = true
        viewModelScope.launch {
            folderScanner.scanFolderTree(treeUri)
                .onSuccess { scan ->
                    syncScannedTracksToCloud(scan.folderLabel, scan.tracks)
                }
                .onFailure { e ->
                    emitToast(e.message ?: "Folder scan failed", isError = true)
                }
            _isScanningFolder.value = false
        }
    }

    fun importPickedAudioFiles(uris: List<Uri>) {
        if (uris.isEmpty() || _isScanningFolder.value) return
        _isScanningFolder.value = true
        viewModelScope.launch {
            folderScanner.scanPickedFiles(uris)
                .onSuccess { scan ->
                    syncScannedTracksToCloud(scan.folderLabel, scan.tracks)
                }
                .onFailure { e ->
                    emitToast(e.message ?: "Audio import failed", isError = true)
                }
            _isScanningFolder.value = false
        }
    }

    fun scanDeviceMediaStore() {
        if (_isScanningFolder.value) return
        _isScanningFolder.value = true
        viewModelScope.launch {
            folderScanner.scanMediaStore()
                .onSuccess { scan ->
                    syncScannedTracksToCloud(scan.folderLabel, scan.tracks)
                }
                .onFailure { e ->
                    emitToast(e.message ?: "MediaStore scan failed", isError = true)
                }
            _isScanningFolder.value = false
        }
    }

    private suspend fun syncScannedTracksToCloud(folderLabel: String, tracks: List<CloudTrack>) {
        if (tracks.isEmpty()) {
            emitToast("No audio files found in $folderLabel")
            return
        }
        val savedIds = mutableListOf<String>()
        if (isGuest) {
            tracks.forEach { savedIds.add(upsertGuestTrack(it)) }
            if (savedIds.isNotEmpty()) {
                val pl = CloudPlaylist(
                    id = "guest_folder_${System.currentTimeMillis()}",
                    userId = userId,
                    name = "$folderLabel (Device)",
                    description = "${savedIds.size} local tracks ready to play offline.",
                    source = PlaylistSource.FOLDER.name,
                    trackIds = savedIds,
                    moodTag = "Local Folder"
                )
                _playlists.update { listOf(pl) + it }
                emitToast("Added ${savedIds.size} tracks from $folderLabel locally")
            }
            return
        }
        tracks.forEach { t ->
            repo.upsertTrack(t).onSuccess { savedIds.add(it) }
        }
        if (savedIds.isNotEmpty()) {
            repo.createPlaylist(
                name = "$folderLabel (Device)",
                description = "${savedIds.size} local tracks indexed & metadata synced to your Lowkey cloud account.",
                source = PlaylistSource.FOLDER,
                trackIds = savedIds,
                moodTag = "Local Folder"
            )
            emitToast("Synced ${savedIds.size} tracks from $folderLabel to your account")
        }
    }

    fun fetchLyricsForTrack(track: CloudTrack) {
        lyricsJob?.cancel()
        _aiTranslationState.value = UiState.Idle
        _lyricsStatus.value = UiState.Loading
        playbackController.setLyrics(emptyList())
        val trackKey = "${track.artist}_${track.title}"
        lyricsJob = viewModelScope.launch {
            // Check Firestore lyrics cache first only when signed in
            if (!isGuest) {
                val cached = repo.getCachedLyrics(trackKey)
                if (cached != null && (cached.syncedLrc.isNotBlank() || cached.plainText.isNotBlank())) {
                    val lines = LrcLibApi.parseLrc(cached.syncedLrc).ifEmpty {
                        cached.plainText.lines().filter { it.isNotBlank() }
                            .mapIndexed { idx, line -> LyricLine(idx * 4000L, line) }
                    }
                    playbackController.setLyrics(lines)
                    _lyricsStatus.value = UiState.Success(lines)
                    return@launch
                }
            }
            lrcLibApi.fetchLyrics(track.title, track.artist, track.album, track.durationMs)
                .onSuccess { payload ->
                    if (payload == null || payload.lines.isEmpty()) {
                        _lyricsStatus.value = UiState.Error("No synced lyrics found on LRCLib for this track yet.")
                    } else {
                        playbackController.setLyrics(payload.lines)
                        _lyricsStatus.value = UiState.Success(payload.lines)
                        if (!isGuest) {
                            repo.saveCachedLyrics(
                                trackKey = trackKey,
                                syncedLrc = payload.syncedLrc,
                                plainText = payload.plainLyrics
                            )
                        }
                    }
                }
                .onFailure { e ->
                    _lyricsStatus.value = UiState.Error(e.message ?: "Unable to fetch synced lyrics.")
                }
        }
    }

    fun translateCurrentLyrics(language: String) {
        val track = playback.value.currentTrack ?: return
        val lines = playback.value.lyrics
        if (lines.isEmpty()) {
            _aiTranslationState.value = UiState.Error("No lyrics loaded to translate.")
            return
        }
        _aiTranslationState.value = UiState.Loading
        viewModelScope.launch {
            val snippet = lines.take(28).joinToString("\n") { it.text }
            aiDjService.translateOrExplainLyrics(track.title, track.artist, snippet, language)
                .onSuccess { result -> _aiTranslationState.value = UiState.Success(result) }
                .onFailure { e -> _aiTranslationState.value = UiState.Error(e.message ?: "AI translation failed.") }
        }
    }

    fun runAiMoodDj(prompt: String) {
        if (prompt.isBlank()) return
        _aiMoodState.value = UiState.Loading
        viewModelScope.launch {
            aiDjService.generateMoodPlaylist(prompt)
                .onSuccess { moodResult ->
                    val matched = mutableListOf<CloudTrack>()
                    for (q in moodResult.searchQueries.take(4)) {
                        audiusApi.searchTracks(q, limit = 4).onSuccess { list ->
                            matched.addAll(list)
                        }
                    }
                    val unique = matched.distinctBy { it.externalId }.take(14)
                    val savedIds = mutableListOf<String>()
                    if (isGuest) {
                        unique.forEach { savedIds.add(upsertGuestTrack(it)) }
                        if (savedIds.isNotEmpty()) {
                            val pl = CloudPlaylist(
                                id = "guest_ai_${System.currentTimeMillis()}",
                                userId = userId,
                                name = moodResult.playlistName,
                                description = moodResult.vibeSummary,
                                source = PlaylistSource.AI_DJ.name,
                                trackIds = savedIds,
                                moodTag = moodResult.moodTag,
                                coverUrl = unique.firstOrNull()?.artworkUrl.orEmpty()
                            )
                            _playlists.update { listOf(pl) + it }
                        }
                    } else {
                        unique.forEach { t ->
                            repo.upsertTrack(t).onSuccess { savedIds.add(it) }
                        }
                        if (savedIds.isNotEmpty()) {
                            repo.createPlaylist(
                                name = moodResult.playlistName,
                                description = moodResult.vibeSummary,
                                source = PlaylistSource.AI_DJ,
                                trackIds = savedIds,
                                moodTag = moodResult.moodTag,
                                coverUrl = unique.firstOrNull()?.artworkUrl.orEmpty()
                            )
                        }
                    }
                    _aiMoodState.value = UiState.Success(moodResult to unique)
                    emitToast("AI Mood DJ built \"${moodResult.playlistName}\"")
                }
                .onFailure { e ->
                    _aiMoodState.value = UiState.Error(e.message ?: "AI Mood DJ failed.")
                }
        }
    }

    fun generateWeeklyRecap() {
        _weeklyRecapState.value = UiState.Loading
        viewModelScope.launch {
            val logs = _listeningLogs.value
            val topArtists = logs.groupingBy { it.artist }.eachCount()
                .entries.sortedByDescending { it.value }.map { it.key }
            val topGenres = logs.groupingBy { it.genre.ifBlank { "Electronic" } }.eachCount()
                .entries.sortedByDescending { it.value }.map { it.key }
            aiDjService.generateWeeklyVibeRecap(
                minutesListened = _profile.value.totalMinutesListened,
                topArtists = topArtists,
                topGenres = topGenres,
                streakDays = _profile.value.dailyStreak
            ).onSuccess { _weeklyRecapState.value = UiState.Success(it) }
                .onFailure { e -> _weeklyRecapState.value = UiState.Error(e.message ?: "Recap generation failed.") }
        }
    }

    fun handleSpotifyCallbackUri(uri: Uri) {
        if (_isSyncingSpotify.value) return
        _isSyncingSpotify.value = true
        viewModelScope.launch {
            spotifyManager.handleAuthCallback(uri)
                .onSuccess { sp ->
                    if (isGuest) {
                        _profile.update { it.copy(spotifyConnected = true, spotifyDisplayName = sp.displayName) }
                    } else {
                        repo.updateProfilePreferences(
                            mapOf("spotifyConnected" to true, "spotifyDisplayName" to sp.displayName)
                        )
                    }
                    emitToast("Connected Spotify as ${sp.displayName}")
                    syncSpotifyLibraryInternal()
                }
                .onFailure { e ->
                    emitToast(e.message ?: "Spotify connection failed", isError = true)
                }
            _isSyncingSpotify.value = false
        }
    }

    fun syncSpotifyLibrary() {
        if (_isSyncingSpotify.value) return
        _isSyncingSpotify.value = true
        viewModelScope.launch {
            syncSpotifyLibraryInternal()
            _isSyncingSpotify.value = false
        }
    }

    private suspend fun syncSpotifyLibraryInternal() {
        spotifyManager.syncLibraryFromSpotify()
            .onSuccess { imported ->
                if (isGuest) {
                    imported.savedTracks.forEach { upsertGuestTrack(it) }
                    imported.playlists.forEach { (pl, tracks) ->
                        val ids = tracks.map { upsertGuestTrack(it) }
                        val localPl = pl.copy(
                            id = "guest_sp_${pl.name.hashCode()}_${System.currentTimeMillis()}",
                            userId = userId,
                            source = PlaylistSource.SPOTIFY.name,
                            trackIds = ids,
                            moodTag = "Spotify Sync"
                        )
                        _playlists.update { listOf(localPl) + it }
                    }
                } else {
                    imported.savedTracks.forEach { repo.upsertTrack(it) }
                    imported.playlists.forEach { (pl, tracks) ->
                        val ids = mutableListOf<String>()
                        tracks.forEach { t -> repo.upsertTrack(t).onSuccess { ids.add(it) } }
                        repo.createPlaylist(
                            name = pl.name,
                            description = pl.description,
                            source = PlaylistSource.SPOTIFY,
                            trackIds = ids,
                            moodTag = "Spotify Sync",
                            coverUrl = pl.coverUrl
                        )
                    }
                }
                emitToast("Synced ${imported.playlists.size} Spotify playlists & ${imported.savedTracks.size} saved tracks")
            }
            .onFailure { e ->
                emitToast(e.message ?: "Spotify sync failed", isError = true)
            }
    }

    fun disconnectSpotify() {
        spotifyManager.disconnect()
        if (isGuest) {
            _profile.update { it.copy(spotifyConnected = false, spotifyDisplayName = "") }
            emitToast("Spotify account disconnected")
            return
        }
        viewModelScope.launch {
            repo.updateProfilePreferences(mapOf("spotifyConnected" to false, "spotifyDisplayName" to ""))
            emitToast("Spotify account disconnected")
        }
    }

    fun updateSocialIntegrations(lastFmUser: String, discordStatus: String) {
        if (isGuest) {
            _profile.update {
                it.copy(
                    lastFmUsername = lastFmUser.trim().take(100),
                    discordStatusText = discordStatus.trim().take(160)
                )
            }
            emitToast("Integration settings saved locally")
            return
        }
        viewModelScope.launch {
            repo.updateProfilePreferences(
                mapOf(
                    "lastFmUsername" to lastFmUser.trim().take(100),
                    "discordStatusText" to discordStatus.trim().take(160)
                )
            ).onSuccess { emitToast("Integration settings saved to cloud") }
                .onFailure { e -> emitToast(e.message ?: "Save failed", isError = true) }
        }
    }

    fun importPlaylistFromText(name: String, rawText: String) {
        val parsed = integrations.parsePlaylistText(rawText)
        if (parsed.isEmpty()) {
            emitToast("No tracks found in pasted text", isError = true)
            return
        }
        viewModelScope.launch {
            val savedIds = mutableListOf<String>()
            parsed.take(15).forEach { line ->
                val found = audiusApi.searchTracks("${line.title} ${line.artist}", limit = 1)
                    .getOrNull()?.firstOrNull()
                val track = found ?: CloudTrack(
                    title = line.title,
                    artist = line.artist,
                    genre = "Imported",
                    source = TrackSource.SPOTIFY.name,
                    streamOrUri = "https://open.spotify.com/search/${Uri.encode("${line.title} ${line.artist}")}",
                    cloudSyncStatus = CloudSyncStatus.LINKED.name,
                    externalId = "imp_${line.title.hashCode()}"
                )
                if (isGuest) savedIds.add(upsertGuestTrack(track))
                else repo.upsertTrack(track).onSuccess { savedIds.add(it) }
            }
            val safeName = name.ifBlank { "Imported Mix" }
            if (isGuest) {
                val pl = CloudPlaylist(
                    id = "guest_imp_${System.currentTimeMillis()}",
                    userId = userId,
                    name = safeName,
                    description = "Imported ${savedIds.size} tracks locally in Guest Mode.",
                    source = PlaylistSource.IMPORT.name,
                    trackIds = savedIds,
                    moodTag = "Imported"
                )
                _playlists.update { listOf(pl) + it }
                emitToast("Imported ${savedIds.size} tracks into \"$safeName\"")
            } else {
                repo.createPlaylist(
                    name = safeName,
                    description = "Imported ${savedIds.size} tracks into your Lowkey cloud library.",
                    source = PlaylistSource.IMPORT,
                    trackIds = savedIds,
                    moodTag = "Imported"
                ).onSuccess {
                    emitToast("Imported ${savedIds.size} tracks into \"$safeName\"")
                }
            }
        }
    }

    override fun onCleared() {
        playbackController.release()
        super.onCleared()
    }
}
