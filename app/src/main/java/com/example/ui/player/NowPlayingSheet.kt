package com.example.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.LyricCardExporter
import com.example.media.PlaybackUiState
import com.example.media.RepeatModeState
import com.example.model.CloudTrack
import com.example.model.LyricLine
import com.example.model.PlayerSkinId
import com.example.model.UiState
import com.example.ui.components.AuraCard
import com.example.ui.components.AuraVfxBackground
import com.example.ui.components.SonicPulseAura
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackRow
import com.example.ui.components.VfxWaveformVisualizer
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.LocalAuraVisualConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    state: PlaybackUiState,
    activeSkin: PlayerSkinId,
    lyricsState: UiState<List<LyricLine>>,
    aiTranslationState: UiState<String>,
    isFavorite: Boolean,
    onSelectSkin: (PlayerSkinId) -> Unit,
    onDismiss: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (CloudTrack) -> Unit,
    onTranslateLyrics: (String) -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onPlayQueueTrack: (CloudTrack, List<CloudTrack>) -> Unit = { _, _ -> },
    onToast: (String, Boolean) -> Unit
) {
    val track = state.currentTrack ?: return
    val cfg = LocalAuraVisualConfig.current
    val palette = cfg.palette
    val context = LocalContext.current
    var showTimerMenu by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }

    AuraVfxBackground(isPlaying = state.isPlaying) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Mochy-style sheet drag pill handle
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(palette.onBackground.copy(alpha = 0.28f))
                    )
                }
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_player_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Minimize player",
                        tint = palette.onBackground,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "NOW PLAYING • ${track.source}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary
                    )
                    Text(
                        text = track.album.ifBlank { activeSkin.displayName },
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { showQueueSheet = true }, modifier = Modifier.testTag("open_queue_button")) {
                    Icon(
                        imageVector = Icons.Rounded.QueueMusic,
                        contentDescription = "Up next queue",
                        tint = palette.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(onClick = { showTimerMenu = !showTimerMenu }) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = "Sleep timer",
                        tint = if (state.sleepTimerRemainingSec > 0) palette.secondary else palette.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(
                    onClick = {
                        val snippet = if (state.lyrics.isNotEmpty()) {
                            val idx = state.activeLyricIndex.coerceAtLeast(0)
                            state.lyrics.drop(idx).take(4).joinToString("\n") { it.text }
                        } else {
                            "\"Now spinning on Lowkey\""
                        }
                        LyricCardExporter.shareLyricPoster(
                            context = context,
                            title = track.title,
                            artist = track.artist,
                            lyricsText = snippet,
                            templateLabel = cfg.templateId.displayName,
                            startColor = palette.backgroundAlt.toArgb(),
                            endColor = palette.background.toArgb(),
                            accentColor = palette.primary.toArgb()
                        ).onFailure {
                            onToast(it.message ?: "Could not share lyric card", true)
                        }
                    },
                    modifier = Modifier.testTag("share_lyric_card_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share lyric poster card",
                        tint = palette.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            if (showTimerMenu) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0 to "Off", 10 to "10m", 20 to "20m", 30 to "30m", 60 to "60m").forEach { (mins, label) ->
                        FilterChip(
                            selected = if (mins == 0) state.sleepTimerRemainingSec == 0 else false,
                            onClick = {
                                onSetSleepTimer(mins)
                                showTimerMenu = false
                                onToast(if (mins == 0) "Sleep timer cleared" else "Sleep timer set for $mins min", false)
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // 6 Player Skin Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlayerSkinId.entries.forEach { skin ->
                    FilterChip(
                        selected = skin == activeSkin,
                        onClick = { onSelectSkin(skin) },
                        label = {
                            Text(
                                text = skin.displayName,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.primary,
                            selectedLabelColor = palette.onPrimary
                        ),
                        modifier = Modifier.testTag("player_skin_${skin.name.lowercase()}")
                    )
                }
            }

            // Main skin canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                AnimatedContent(targetState = activeSkin, label = "skin") { skin ->
                    when (skin) {
                        PlayerSkinId.GLASS -> GlassPlayerContent(track, state)
                        PlayerSkinId.VINYL -> VinylWaveTonearmSkin(track, state)
                        PlayerSkinId.CASSETTE -> CassetteQueueSkin(track, state)
                        PlayerSkinId.CD_ARCHIVE -> CdArchiveSkin(track, state)
                        PlayerSkinId.IPOD -> IpodPlayerContent(track, state, onTogglePlay, onNext, onPrevious)
                        PlayerSkinId.KARAOKE -> KaraokeLyricsContent(
                            state = state,
                            lyricsState = lyricsState,
                            aiTranslationState = aiTranslationState,
                            onSeek = onSeek,
                            onTranslate = onTranslateLyrics
                        )
                        PlayerSkinId.BEDSIDE -> BedsideClockContent(track, state)
                        PlayerSkinId.POSTER -> PosterPlayerContent(track, state)
                        PlayerSkinId.ROYAL_FLUSH -> RoyalFlushSkin(track, state)
                    }
                }
            }

            // Error notice if any
            state.errorMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.tertiary.copy(alpha = 0.2f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        maxLines = 2
                    )
                }
            }

            // Track title + favorite row (hidden on iPod/Bedside for pure aesthetic)
            if (activeSkin != PlayerSkinId.IPOD && activeSkin != PlayerSkinId.BEDSIDE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { onToggleFavorite(track) }) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorite track",
                            tint = if (isFavorite) palette.tertiary else palette.onBackground,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            // Scrubber
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                val maxDur = state.durationMs.coerceAtLeast(1L).toFloat()
                val curPos = state.positionMs.coerceIn(0L, state.durationMs.coerceAtLeast(1L)).toFloat()
                Slider(
                    value = curPos,
                    onValueChange = { onSeek(it.toLong()) },
                    valueRange = 0f..maxDur,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.primary,
                        activeTrackColor = palette.primary,
                        inactiveTrackColor = palette.surfaceVariant
                    )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatDurationMs(state.positionMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedText
                    )
                    if (state.sleepTimerRemainingSec > 0) {
                        Text(
                            text = "Sleep ${state.sleepTimerRemainingSec / 60}:${(state.sleepTimerRemainingSec % 60).toString().padStart(2, '0')}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondary
                        )
                    }
                    Text(
                        text = formatDurationMs(state.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedText
                    )
                }
            }

            // Transport controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (state.shuffleEnabled) palette.primary else palette.mutedText,
                        modifier = Modifier.size(24.dp)
                    )
                }
                IconButton(onClick = onPrevious) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous track",
                        tint = palette.onBackground,
                        modifier = Modifier.size(34.dp)
                    )
                }
                SonicPulseAura(isPlaying = state.isPlaying, size = 94.dp, color = palette.primary) {
                    Surface(
                        shape = CircleShape,
                        color = palette.primary,
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onTogglePlay)
                            .testTag("player_play_pause_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (state.isBuffering) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    color = palette.onPrimary,
                                    strokeWidth = 3.dp
                                )
                            } else {
                                Icon(
                                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                                    tint = palette.onPrimary,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }
                    }
                }
                IconButton(onClick = onNext) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next track",
                        tint = palette.onBackground,
                        modifier = Modifier.size(34.dp)
                    )
                }
                IconButton(onClick = onCycleRepeat) {
                    Icon(
                        imageVector = if (state.repeatMode == RepeatModeState.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Repeat mode",
                        tint = if (state.repeatMode != RepeatModeState.OFF) palette.primary else palette.mutedText,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
        }

        if (showQueueSheet) {
            ModalBottomSheet(
                onDismissRequest = { showQueueSheet = false },
                containerColor = palette.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Up Next Queue (${state.queue.size})", style = MaterialTheme.typography.titleLarge, color = palette.onSurface)
                    if (state.queue.isEmpty()) {
                        Text("Play a playlist or trending mix to fill your queue.", style = MaterialTheme.typography.bodyMedium, color = palette.mutedText)
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(320.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(state.queue) { _, qTrack ->
                                TrackRow(
                                    track = qTrack,
                                    isCurrent = qTrack.streamOrUri == track.streamOrUri,
                                    isPlaying = state.isPlaying,
                                    onPlay = {
                                        onPlayQueueTrack(qTrack, state.queue)
                                        showQueueSheet = false
                                    },
                                    onToggleFavorite = { onToggleFavorite(qTrack) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassPlayerContent(track: CloudTrack, state: PlaybackUiState) {
    val palette = LocalAuraVisualConfig.current.palette
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(286.dp)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                palette.primary.copy(alpha = if (state.isPlaying) 0.50f else 0.25f),
                                palette.secondary.copy(alpha = 0.14f),
                                Color.Transparent
                            )
                        ),
                        CircleShape
                    )
            )
            TrackArtwork(
                artworkUrl = track.artworkUrl,
                contentDescription = track.title,
                size = 258.dp,
                cornerRadiusDp = LocalAuraVisualConfig.current.cornerRadiusDp + 8
            )
        }
        Spacer(Modifier.height(14.dp))
        VfxWaveformVisualizer(
            isPlaying = state.isPlaying,
            barCount = 18,
            height = 22.dp,
            barWidth = 3.dp
        )
        Spacer(Modifier.height(10.dp))
        val line = state.lyrics.getOrNull(state.activeLyricIndex)?.text
            ?: "${state.audioPreset.name} • ${String.format(Locale.US, "%.2fx", state.audioPreset.playbackSpeed)}"
        Text(
            text = line,
            style = MaterialTheme.typography.titleMedium,
            color = palette.secondary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

@Composable
private fun VinylPlayerContent(track: CloudTrack, state: PlaybackUiState) {
    val palette = LocalAuraVisualConfig.current.palette
    val infinite = rememberInfiniteTransition(label = "vinyl")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "spin"
    )
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(280.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .rotate(if (state.isPlaying) spin else 0f)
            ) {
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)
                drawCircle(color = Color(0xFF0E0E12), radius = radius, center = center)
                listOf(0.92f, 0.80f, 0.68f, 0.56f).forEach { r ->
                    drawCircle(
                        color = Color.White.copy(alpha = 0.08f),
                        radius = radius * r,
                        center = center,
                        style = Stroke(width = 2f)
                    )
                }
                drawCircle(
                    color = palette.primary.copy(alpha = 0.45f),
                    radius = radius * 0.96f,
                    center = center,
                    style = Stroke(width = 4f)
                )
            }
            Box(
                modifier = Modifier
                    .size(126.dp)
                    .rotate(if (state.isPlaying) spin else 0f)
                    .clip(CircleShape)
            ) {
                TrackArtwork(
                    artworkUrl = track.artworkUrl,
                    contentDescription = "Vinyl label art",
                    size = 126.dp,
                    cornerRadiusDp = 64
                )
            }
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(palette.background)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = if (state.isPlaying) "33⅓ RPM • ANALOG SPIN" else "TURNTABLE PAUSED",
            style = MaterialTheme.typography.labelLarge,
            color = palette.primary
        )
    }
}

@Composable
private fun IpodPlayerContent(
    track: CloudTrack,
    state: PlaybackUiState,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit
) {
    val palette = LocalAuraVisualConfig.current.palette
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .height(168.dp),
            shape = RoundedCornerShape(18.dp),
            color = palette.surfaceVariant,
            border = BorderStroke(3.dp, palette.borderColor)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("LOWKEY POD • ${if (state.isPlaying) "PLAY" else "PAUSE"}", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                    Spacer(Modifier.height(8.dp))
                    Text(track.title, style = MaterialTheme.typography.titleLarge, color = palette.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    Text(track.artist, style = MaterialTheme.typography.bodyMedium, color = palette.mutedText, maxLines = 1)
                }
                Spacer(Modifier.width(10.dp))
                TrackArtwork(artworkUrl = track.artworkUrl, contentDescription = track.title, size = 100.dp, cornerRadiusDp = 12)
            }
        }
        Spacer(Modifier.height(22.dp))
        Surface(
            modifier = Modifier.size(188.dp),
            shape = CircleShape,
            color = palette.surface,
            border = BorderStroke(2.dp, palette.borderColor)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    "MENU",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.mutedText,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 18.dp)
                )
                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 8.dp)
                ) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = palette.onSurface)
                }
                IconButton(
                    onClick = onNext,
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 8.dp)
                ) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = palette.onSurface)
                }
                IconButton(
                    onClick = onTogglePlay,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
                ) {
                    Icon(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause", tint = palette.onSurface)
                }
                Surface(
                    modifier = Modifier.size(64.dp).clip(CircleShape).clickable(onClick = onTogglePlay),
                    shape = CircleShape,
                    color = palette.primary
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("OK", style = MaterialTheme.typography.labelLarge, color = palette.onPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun KaraokeLyricsContent(
    state: PlaybackUiState,
    lyricsState: UiState<List<LyricLine>>,
    aiTranslationState: UiState<String>,
    onSeek: (Long) -> Unit,
    onTranslate: (String) -> Unit
) {
    val cfg = LocalAuraVisualConfig.current
    val palette = cfg.palette
    val listState = rememberLazyListState()

    LaunchedEffect(state.activeLyricIndex) {
        if (state.activeLyricIndex >= 0) {
            listState.animateScrollToItem((state.activeLyricIndex - 2).coerceAtLeast(0))
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.AutoAwesome, "AI Translate", tint = palette.secondary, modifier = Modifier.size(18.dp))
            listOf("Hindi", "English", "Romanize", "Meaning").forEach { lang ->
                FilterChip(
                    selected = false,
                    onClick = { onTranslate(lang) },
                    label = { Text(lang, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        if (aiTranslationState is UiState.Success) {
            AuraCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                containerColor = palette.surfaceVariant,
                accentBorder = true
            ) {
                Text(
                    text = aiTranslationState.data,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurface,
                    modifier = Modifier.padding(12.dp),
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else if (aiTranslationState is UiState.Loading) {
            Row(modifier = Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = palette.secondary)
                Spacer(Modifier.width(8.dp))
                Text("Gemini AI decoding lyrics…", style = MaterialTheme.typography.labelMedium, color = palette.secondary)
            }
        }

        when {
            lyricsState is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = palette.primary)
                        Spacer(Modifier.height(10.dp))
                        Text("Fetching live synced lyrics from LRCLib…", style = MaterialTheme.typography.bodyMedium, color = palette.mutedText)
                    }
                }
            }
            state.lyrics.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val msg = (lyricsState as? UiState.Error)?.message ?: "Play any track to sync live lyrics."
                    Text(msg, style = MaterialTheme.typography.bodyLarge, color = palette.mutedText, textAlign = TextAlign.Center)
                }
            }
            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(state.lyrics) { index, line ->
                        val isActive = index == state.activeLyricIndex
                        Text(
                            text = line.text,
                            fontSize = ((if (isActive) 24 else 18) * cfg.lyricScale).sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            lineHeight = ((if (isActive) 32 else 25) * cfg.lyricScale).sp,
                            color = if (isActive) palette.primary else palette.mutedText.copy(alpha = 0.65f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSeek(line.timeMs) }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BedsideClockContent(track: CloudTrack, state: PlaybackUiState) {
    val palette = LocalAuraVisualConfig.current.palette
    val clock = remember(state.positionMs / 1000L) {
        SimpleDateFormat("HH:mm", Locale.US).format(Date())
    }
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = clock,
            fontSize = 86.sp,
            fontWeight = FontWeight.Bold,
            color = palette.primary
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = track.title,
            style = MaterialTheme.typography.titleLarge,
            color = palette.onBackground,
            textAlign = TextAlign.Center
        )
        Text(
            text = track.artist,
            style = MaterialTheme.typography.bodyLarge,
            color = palette.mutedText
        )
        Spacer(Modifier.height(22.dp))
        TrackArtwork(artworkUrl = track.artworkUrl, contentDescription = track.title, size = 86.dp, cornerRadiusDp = 16)
    }
}

@Composable
private fun PosterPlayerContent(track: CloudTrack, state: PlaybackUiState) {
    val palette = LocalAuraVisualConfig.current.palette
    AuraCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        accentBorder = true,
        containerColor = palette.surface
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("EDITION // ${track.source}", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                Text(track.genre.uppercase(), style = MaterialTheme.typography.labelSmall, color = palette.mutedText)
            }
            Spacer(Modifier.height(10.dp))
            TrackArtwork(
                artworkUrl = track.artworkUrl,
                contentDescription = track.title,
                size = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.18f)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = track.title.uppercase(),
                style = MaterialTheme.typography.headlineMedium,
                color = palette.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = state.lyrics.getOrNull(state.activeLyricIndex)?.text ?: track.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
