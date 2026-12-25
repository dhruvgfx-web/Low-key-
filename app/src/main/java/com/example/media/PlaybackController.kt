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
    private val onTrackCompletedLog: (CloudTrack, Long) -> Unit = { _, _ -> }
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
    private var vinylCrackleJob: Job? = null
    private var vinylAudioTrack: AudioTrack? = null
    private var trackPlayStartMs: Long = 0L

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

    fun playTrack(track: CloudTrack, newQueue: List<CloudTrack> = emptyList()) {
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
            player.play()
            trackPlayStartMs = System.currentTimeMillis()
            onTrackStarted(track)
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

    fun togglePlayPause() {
        if (_state.value.currentTrack == null) return
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0L)
            }
            player.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val target = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L))
        player.seekTo(target)
        updatePositionAndLyric(target)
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
            else -> return
        }
        playTrack(nextTrack, q)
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
        val speed = preset.playbackSpeed.toFloat().coerceIn(0.5f, 2.0f)
        val pitch = preset.playbackPitch.toFloat().coerceIn(0.5f, 2.0f)
        player.playbackParameters = PlaybackParameters(speed, pitch)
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

    private fun startSpatial8d() {
        spatial8dJob?.cancel()
        spatial8dJob = scope.launch {
            var angle = 0.0
            while (isActive && _state.value.audioPreset.spatial8dEnabled && player.isPlaying) {
                // Gentle breathing spatial swell creating an ambient 8D motion feel on ExoPlayer
                val swell = 0.72f + 0.28f * ((sin(angle) + 1.0) / 2.0).toFloat()
                player.volume = swell
                angle += 0.11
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

    fun release() {
        progressJob?.cancel()
        sleepTimerJob?.cancel()
        spatial8dJob?.cancel()
        stopVinylCrackle()
        audioLabEngine.release()
        player.release()
        scope.cancel()
    }
}
