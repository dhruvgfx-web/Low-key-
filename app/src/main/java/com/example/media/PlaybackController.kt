package com.example.media

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.model.AudioPreset
import com.example.model.CloudTrack
import com.example.model.LyricLine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sin
import kotlin.random.Random

enum class RepeatModeState { OFF, ALL, ONE }

data class PlaybackUiState(
    val currentTrack: CloudTrack? = null,
    val queue: List<CloudTrack> = emptyList(),
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val lyrics: List<LyricLine> = emptyList(),
    val activeLyricIndex: Int = -1,
    val sleepTimerRemainingSec: Int = 0,
    val audioPreset: AudioPreset = AudioPreset(),
    val errorMessage: String? = null,
    val audioSessionId: Int = 0
)

@OptIn(UnstableApi::class)
class PlaybackController(
    context: Context,
    private val onTrackStarted: (CloudTrack) -> Unit = {},
    private val onTrackCompletedLog: (CloudTrack, Long) -> Unit = { _, _ -> },
    private val onTrackSkipped: (CloudTrack, Long) -> Unit = { _, _ -> },
    private val onQueueRunningLow: (CloudTrack) -> Unit = {}
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioLabEngine = AudioLabEngine()

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val player: ExoPlayer = ExoPlayer.Builder(context.applicationContext)
        .setAudioAttributes(
            androidx.media3.common.AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var spatial8dJob: Job? = null
    private var crossmixJob: Job? = null
    private var restoreVolumeJob: Job? = null
    private var vinylCrackleJob: Job? = null
    private var vinylAudioTrack: AudioTrack? = null
    private var scratchSfxJob: Job? = null
    private var scratchAudioTrack: AudioTrack? = null
    private var needleSfxJob: Job? = null
    private var trackPlayStartMs: Long = 0L

    private var isScratching: Boolean = false
    private var wasPlayingBeforeScratch: Boolean = false
    private var vinylRpmMultiplier: Float = 1f
    private var lastScratchSeekWallMs: Long = 0L
    @Volatile private var scratchCrackleIntensity: Float = 0f

    init {
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                val buffering = playbackState == Player.STATE_BUFFERING
                val dur = player.duration.coerceAtLeast(0L)
                _state.update {
                    it.copy(
                        isBuffering = buffering,
                        durationMs = if (dur > 0) dur else (it.currentTrack?.durationMs ?: 0L),
                        audioSessionId = player.audioSessionId
                    )
                }
                if (playbackState == Player.STATE_READY) {
                    audioLabEngine.attachToSession(player.audioSessionId)
                    audioLabEngine.applyPreset(_state.value.audioPreset)
                }
                if (playbackState == Player.STATE_ENDED) {
                    val finished = _state.value.currentTrack
                    if (finished != null) {
                        val played = (System.currentTimeMillis() - trackPlayStartMs).coerceAtLeast(1000L)
                        onTrackCompletedLog(finished, played)
                    }
                    playNext(autoAdvance = true)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying, errorMessage = if (isPlaying) null else it.errorMessage) }
                if (isPlaying) {
                    startProgressTicker()
                    if (_state.value.audioPreset.spatial8dEnabled) startSpatial8d()
                    if (_state.value.audioPreset.vinylCrackleEnabled) startVinylCrackle()
                } else {
                    progressJob?.cancel()
                    spatial8dJob?.cancel()
                    stopVinylCrackle()
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                audioLabEngine.attachToSession(audioSessionId)
                audioLabEngine.applyPreset(_state.value.audioPreset)
                _state.update { it.copy(audioSessionId = audioSessionId) }
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.e("PlaybackController", "ExoPlayer error: ${error.errorCodeName}", error)
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = error.localizedMessage ?: "Unable to stream this track right now."
                    )
                }
            }
        })
    }

    fun playTrack(
        track: CloudTrack,
        newQueue: List<CloudTrack> = emptyList(),
        autoAdvanced: Boolean = false
    ) {
        if (track.streamOrUri.startsWith("https://open.spotify.com/")) {
            _state.update {
                it.copy(
                    currentTrack = track,
                    queue = if (newQueue.isNotEmpty()) newQueue else it.queue,
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "Full Spotify track opens in Spotify app (no preview clip provided by Spotify API)."
                )
            }
            return
        }
        val prevTrack = _state.value.currentTrack
        val prevElapsed = if (trackPlayStartMs > 0L) System.currentTimeMillis() - trackPlayStartMs else 0L
        if (!autoAdvanced && prevTrack != null &&
            prevTrack.streamOrUri != track.streamOrUri &&
            prevElapsed in 1_200L..20_000L
        ) {
            onTrackSkipped(prevTrack, prevElapsed)
        }
        val queueToUse = when {
            newQueue.isNotEmpty() -> newQueue
            _state.value.queue.any { it.streamOrUri == track.streamOrUri } -> _state.value.queue
            else -> listOf(track) + _state.value.queue.take(30)
        }
        _state.update {
            it.copy(
                currentTrack = track,
                queue = queueToUse,
                positionMs = 0L,
                durationMs = track.durationMs,
                activeLyricIndex = -1,
                lyrics = emptyList(),
                errorMessage = null,
                isBuffering = true
            )
        }
        try {
            val mediaItem = MediaItem.fromUri(Uri.parse(track.streamOrUri))
            player.setMediaItem(mediaItem)
            applyPlaybackParameters(_state.value.audioPreset)
            player.prepare()
            startCrossmixFadeIn()
            player.play()
            trackPlayStartMs = System.currentTimeMillis()
            onTrackStarted(track)
            val idx = queueToUse.indexOfFirst { it.streamOrUri == track.streamOrUri }.takeIf { it >= 0 } ?: 0
            if (queueToUse.lastIndex - idx <= 1) {
                onQueueRunningLow(track)
            }
        } catch (e: Exception) {
            Log.e("PlaybackController", "Failed to start track", e)
            _state.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = e.localizedMessage ?: "Could not open track source."
                )
            }
        }
    }

    fun restoreLastTrack(track: CloudTrack) {
        if (_state.value.currentTrack != null) return
        _state.update {
            it.copy(
                currentTrack = track,
                queue = listOf(track),
                durationMs = track.durationMs,
                positionMs = 0L,
                isPlaying = false,
                isBuffering = false
            )
        }
    }

    fun removeFromQueue(track: CloudTrack) {
        _state.update { st ->
            st.copy(queue = st.queue.filterNot { it.streamOrUri == track.streamOrUri })
        }
    }

    fun clearUpcomingQueue() {
        _state.update { st ->
            val cur = st.currentTrack
            st.copy(queue = if (cur != null) listOf(cur) else emptyList())
        }
    }

    fun appendToQueue(tracks: List<CloudTrack>) {
        if (tracks.isEmpty()) return
        _state.update { st ->
            val existingUris = st.queue.map { it.streamOrUri }.toHashSet()
            val toAdd = tracks.filter { it.streamOrUri.isNotBlank() && it.streamOrUri !in existingUris }
            if (toAdd.isEmpty()) st else st.copy(queue = (st.queue + toAdd).take(40))
        }
    }

    fun stopAndClear() {
        crossmixJob?.cancel()
        spatial8dJob?.cancel()
        stopVinylCrackle()
        player.stop()
        player.clearMediaItems()
        _state.update {
            it.copy(
                currentTrack = null,
                queue = emptyList(),
                isPlaying = false,
                isBuffering = false,
                positionMs = 0L,
                durationMs = 0L,
                lyrics = emptyList(),
                activeLyricIndex = -1,
                errorMessage = null
            )
        }
    }

    fun togglePlayPause() {
        val cur = _state.value.currentTrack ?: return
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.mediaItemCount == 0 && !cur.streamOrUri.startsWith("https://open.spotify.com/")) {
                playTrack(cur, _state.value.queue)
                return
            }
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0L)
            }
            startCrossmixFadeIn(quickResume = true)
            player.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val target = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L))
        player.seekTo(target)
        updatePositionAndLyric(target)
    }

    fun setVinylRpmMultiplier(multiplier: Float) {
        val clamped = multiplier.coerceIn(0.75f, 1.45f)
        if (vinylRpmMultiplier == clamped) return
        vinylRpmMultiplier = clamped
        if (!isScratching) {
            applyPlaybackParameters(_state.value.audioPreset)
        }
    }

    fun pauseForTonearmLift() {
        crossmixJob?.cancel()
        restoreVolumeJob?.cancel()
        if (player.isPlaying) {
            player.pause()
        }
    }

    fun dropTonearmAt(progress: Float, shouldPlay: Boolean) {
        val cur = _state.value.currentTrack ?: return
        playNeedleDropSfx()
        val dur = _state.value.durationMs.coerceAtLeast(1L)
        val target = (progress.coerceIn(0f, 1f) * dur).toLong()
        if (player.mediaItemCount == 0 && !cur.streamOrUri.startsWith("https://open.spotify.com/")) {
            playTrack(cur, _state.value.queue)
            if (target > 0L) player.seekTo(target)
            updatePositionAndLyric(target)
            if (!shouldPlay) player.pause()
            return
        }
        player.seekTo(target)
        updatePositionAndLyric(target)
        if (shouldPlay && !cur.streamOrUri.startsWith("https://open.spotify.com/")) {
            applyPlaybackParameters(_state.value.audioPreset)
            player.volume = 1f
            player.play()
        }
    }

    fun beginVinylScratch() {
        if (isScratching) return
        val cur = _state.value.currentTrack ?: return
        isScratching = true
        wasPlayingBeforeScratch = player.isPlaying || _state.value.isPlaying
        crossmixJob?.cancel()
        restoreVolumeJob?.cancel()
        spatial8dJob?.cancel()
        scratchCrackleIntensity = 0.25f
        if (!cur.streamOrUri.startsWith("https://open.spotify.com/") && player.mediaItemCount == 0) {
            playTrack(cur, _state.value.queue)
        }
        startScratchSfxLoop()
    }

    fun updateVinylScratch(deltaMs: Long, angularVelocityRatio: Float) {
        if (!isScratching) return
        val dur = _state.value.durationMs.coerceAtLeast(1L)
        val basePos = _state.value.positionMs
        val target = (basePos + deltaMs).coerceIn(0L, dur)
        val now = System.currentTimeMillis()
        updatePositionAndLyric(target)
        if (now - lastScratchSeekWallMs >= 45L || kotlin.math.abs(deltaMs) >= 140L) {
            lastScratchSeekWallMs = now
            player.seekTo(target)
        }
        val absVel = kotlin.math.abs(angularVelocityRatio)
        scratchCrackleIntensity = (absVel * 0.65f + 0.14f).coerceIn(0.08f, 1f)
        if (angularVelocityRatio > 0.14f) {
            val targetSpeed = (angularVelocityRatio * vinylRpmMultiplier).coerceIn(0.5f, 2.0f)
            val targetPitch = (0.72f + (angularVelocityRatio * 0.28f)).coerceIn(0.5f, 2.0f)
            try {
                player.playbackParameters = PlaybackParameters(targetSpeed, targetPitch)
                player.volume = (0.55f + (absVel * 0.45f)).coerceIn(0.55f, 1f)
                if (wasPlayingBeforeScratch && !player.isPlaying) {
                    player.play()
                }
            } catch (_: Exception) {}
        } else {
            // Holding still or pulling backward: softly duck forward audio so scratch SFX feels authentic
            player.volume = if (angularVelocityRatio < -0.1f) 0.16f else 0.06f
        }
    }

    fun endVinylScratch(resumePlayback: Boolean? = null) {
        if (!isScratching) {
            stopScratchSfxLoop()
            return
        }
        isScratching = false
        scratchCrackleIntensity = 0f
        stopScratchSfxLoop()
        applyPlaybackParameters(_state.value.audioPreset)
        val shouldPlay = resumePlayback ?: wasPlayingBeforeScratch
        if (shouldPlay && _state.value.currentTrack != null &&
            !_state.value.currentTrack!!.streamOrUri.startsWith("https://open.spotify.com/")
        ) {
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0L)
            }
            player.play()
            rampVolumeToOne()
        } else {
            player.pause()
            player.volume = 1f
        }
        if (_state.value.audioPreset.spatial8dEnabled && shouldPlay) {
            startSpatial8d()
        }
    }

    fun playNext(autoAdvance: Boolean = false) {
        val cur = _state.value.currentTrack ?: return
        val q = _state.value.queue
        if (q.isEmpty()) return

        if (autoAdvance && _state.value.repeatMode == RepeatModeState.ONE) {
            player.seekTo(0L)
            player.play()
            return
        }

        val idx = q.indexOfFirst { it.streamOrUri == cur.streamOrUri }.takeIf { it >= 0 } ?: 0
        val nextTrack = when {
            _state.value.shuffleEnabled && q.size > 1 -> {
                val others = q.filterIndexed { index, _ -> index != idx }
                others.random()
            }
            idx + 1 < q.size -> q[idx + 1]
            _state.value.repeatMode == RepeatModeState.ALL || !autoAdvance -> q.first()
            else -> {
                onQueueRunningLow(cur)
                return
            }
        }
        playTrack(nextTrack, q, autoAdvanced = autoAdvance)
    }

    fun playPrevious() {
        if (player.currentPosition > 3500L) {
            seekTo(0L)
            return
        }
        val cur = _state.value.currentTrack ?: return
        val q = _state.value.queue
        if (q.isEmpty()) return
        val idx = q.indexOfFirst { it.streamOrUri == cur.streamOrUri }.takeIf { it >= 0 } ?: 0
        val prevIdx = if (idx > 0) idx - 1 else q.lastIndex
        playTrack(q[prevIdx], q)
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeatMode() {
        _state.update {
            val next = when (it.repeatMode) {
                RepeatModeState.OFF -> RepeatModeState.ALL
                RepeatModeState.ALL -> RepeatModeState.ONE
                RepeatModeState.ONE -> RepeatModeState.OFF
            }
            it.copy(repeatMode = next)
        }
    }

    fun setLyrics(lines: List<LyricLine>) {
        _state.update { it.copy(lyrics = lines) }
        updatePositionAndLyric(player.currentPosition.coerceAtLeast(0L))
    }

    fun updateAudioPreset(preset: AudioPreset) {
        _state.update { it.copy(audioPreset = preset) }
        audioLabEngine.applyPreset(preset)
        applyPlaybackParameters(preset)
        if (preset.spatial8dEnabled && _state.value.isPlaying) {
            startSpatial8d()
        } else {
            spatial8dJob?.cancel()
            player.volume = 1f
        }
        if (preset.vinylCrackleEnabled && _state.value.isPlaying) {
            startVinylCrackle()
        } else {
            stopVinylCrackle()
        }
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingSec = 0) }
            return
        }
        val totalSec = minutes * 60
        _state.update { it.copy(sleepTimerRemainingSec = totalSec) }
        sleepTimerJob = scope.launch {
            var remaining = totalSec
            while (remaining > 0 && isActive) {
                delay(1000L)
                remaining--
                _state.update { it.copy(sleepTimerRemainingSec = remaining) }
                if (remaining in 1..10) {
                    player.volume = remaining / 10f
                }
            }
            player.pause()
            player.volume = 1f
            _state.update { it.copy(sleepTimerRemainingSec = 0) }
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private fun applyPlaybackParameters(preset: AudioPreset) {
        val speed = (preset.playbackSpeed.toFloat() * vinylRpmMultiplier).coerceIn(0.5f, 2.0f)
        val pitch = (preset.playbackPitch.toFloat() * if (vinylRpmMultiplier > 1.1f) 1.08f else 1f).coerceIn(0.5f, 2.0f)
        player.playbackParameters = PlaybackParameters(speed, pitch)
    }

    private fun rampVolumeToOne() {
        restoreVolumeJob?.cancel()
        val startVol = player.volume.coerceIn(0.05f, 1f)
        if (startVol >= 0.96f) {
            player.volume = 1f
            return
        }
        restoreVolumeJob = scope.launch {
            val steps = 8
            for (i in 1..steps) {
                if (!isActive || isScratching) break
                val frac = i.toFloat() / steps.toFloat()
                player.volume = (startVol + (1f - startVol) * frac).coerceIn(0.05f, 1f)
                delay(24L)
            }
            if (!isScratching) player.volume = 1f
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive && player.isPlaying) {
                updatePositionAndLyric(player.currentPosition.coerceAtLeast(0L))
                delay(250L)
            }
        }
    }

    private fun updatePositionAndLyric(posMs: Long) {
        val lines = _state.value.lyrics
        val activeIdx = if (lines.isEmpty()) -1 else {
            lines.indexOfLast { it.timeMs <= posMs + 150L }
        }
        _state.update {
            it.copy(
                positionMs = posMs,
                activeLyricIndex = activeIdx
            )
        }
    }

    private fun startCrossmixFadeIn(quickResume: Boolean = false) {
        crossmixJob?.cancel()
        val fadeSec = _state.value.audioPreset.crossfadeSec.toInt().coerceIn(0, 8)
        if (fadeSec <= 0) {
            player.volume = 1f
            return
        }
        val durationMs = if (quickResume) 260L else (fadeSec * 320L).coerceIn(320L, 1800L)
        val steps = 12
        val stepDelay = (durationMs / steps).coerceAtLeast(16L)
        crossmixJob = scope.launch {
            for (i in 1..steps) {
                if (!isActive) break
                val frac = i.toFloat() / steps.toFloat()
                // Smooth ease-out curve for natural analog fade-in
                val curved = 1f - (1f - frac) * (1f - frac)
                player.volume = curved.coerceIn(0.08f, 1f)
                delay(stepDelay)
            }
            player.volume = 1f
        }
    }

    private fun startSpatial8d() {
        spatial8dJob?.cancel()
        spatial8dJob = scope.launch {
            var angle = 0.0
            while (isActive && _state.value.audioPreset.spatial8dEnabled && player.isPlaying) {
                // Subtle spatial breathing motion keeping headroom clear (no harsh dips)
                val swell = 0.88f + 0.12f * ((sin(angle) + 1.0) / 2.0).toFloat()
                player.volume = swell
                angle += 0.09
                delay(75L)
            }
            player.volume = 1f
        }
    }

    private fun startVinylCrackle() {
        if (vinylCrackleJob?.isActive == true) return
        vinylCrackleJob = scope.launch(Dispatchers.Default) {
            val sampleRate = 22050
            val bufSize = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)
            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufSize)
                    .build()
            } catch (_: Exception) {
                return@launch
            }
            vinylAudioTrack = track
            val pcm = ShortArray(bufSize / 2)
            try {
                track.play()
                while (isActive && _state.value.audioPreset.vinylCrackleEnabled) {
                    for (i in pcm.indices) {
                        val hiss = Random.nextInt(-110, 110)
                        val pop = if (Random.nextFloat() < 0.0012f) Random.nextInt(-1800, 1800) else 0
                        pcm[i] = (hiss + pop).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                    track.write(pcm, 0, pcm.size)
                }
            } catch (_: Exception) {
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Exception) {}
                if (vinylAudioTrack === track) vinylAudioTrack = null
            }
        }
    }

    private fun stopVinylCrackle() {
        vinylCrackleJob?.cancel()
        vinylCrackleJob = null
        try {
            vinylAudioTrack?.stop()
            vinylAudioTrack?.release()
        } catch (_: Exception) {}
        vinylAudioTrack = null
    }

    private fun startScratchSfxLoop() {
        if (scratchSfxJob?.isActive == true) return
        scratchSfxJob = scope.launch(Dispatchers.Default) {
            val sampleRate = 22050
            val bufSize = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(1024)
            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufSize)
                    .build()
            } catch (_: Exception) {
                return@launch
            }
            scratchAudioTrack = track
            val pcm = ShortArray((bufSize / 2).coerceAtLeast(512))
            var lp = 0f
            try {
                track.play()
                while (isActive && isScratching) {
                    val intensity = scratchCrackleIntensity
                    val gain = (intensity * 1450f).toInt().coerceIn(0, 1800)
                    val popChance = (0.001f + intensity * 0.007f).coerceAtMost(0.01f)
                    for (i in pcm.indices) {
                        val raw = Random.nextFloat() * 2f - 1f
                        lp = lp * 0.62f + raw * 0.38f
                        val rub = (lp * gain).toInt()
                        val pop = if (Random.nextFloat() < popChance) Random.nextInt(-2200, 2200) else 0
                        pcm[i] = (rub + pop).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                    track.write(pcm, 0, pcm.size)
                }
            } catch (_: Exception) {
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Exception) {}
                if (scratchAudioTrack === track) scratchAudioTrack = null
            }
        }
    }

    private fun stopScratchSfxLoop() {
        scratchSfxJob?.cancel()
        scratchSfxJob = null
        try {
            scratchAudioTrack?.stop()
            scratchAudioTrack?.release()
        } catch (_: Exception) {}
        scratchAudioTrack = null
    }

    private fun playNeedleDropSfx() {
        needleSfxJob?.cancel()
        needleSfxJob = scope.launch(Dispatchers.Default) {
            val sampleRate = 22050
            val sampleCount = (sampleRate * 0.11f).toInt()
            val pcm = ShortArray(sampleCount)
            for (i in 0 until sampleCount) {
                val t = i.toFloat() / sampleRate
                val env = kotlin.math.exp(-t * 34f)
                val thump = sin(2.0 * Math.PI * (92.0 - t * 280.0) * t).toFloat() * env * 0.65f
                val tick = if (i < 160) (Random.nextFloat() * 2f - 1f) * (1f - i / 160f) * 0.45f else 0f
                pcm[i] = ((thump + tick) * 9000f).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .build()
            } catch (_: Exception) {
                return@launch
            }
            try {
                track.write(pcm, 0, pcm.size)
                track.play()
                delay(180L)
            } catch (_: Exception) {
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Exception) {}
            }
        }
    }

    fun release() {
        progressJob?.cancel()
        sleepTimerJob?.cancel()
        spatial8dJob?.cancel()
        crossmixJob?.cancel()
        restoreVolumeJob?.cancel()
        needleSfxJob?.cancel()
        stopScratchSfxLoop()
        stopVinylCrackle()
        audioLabEngine.release()
        player.release()
        scope.cancel()
    }
}
