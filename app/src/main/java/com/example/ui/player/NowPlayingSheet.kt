package com.example.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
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
import com.example.ui.components.BlurredArtworkBackdrop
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
    onOpenAudioLab: () -> Unit = {},
    onPlayQueueTrack: (CloudTrack, List<CloudTrack>) -> Unit = { _, _ -> },
    onRemoveFromQueue: (CloudTrack) -> Unit = {},
    onClearUpcomingQueue: () -> Unit = {},
    onAddToPlaylist: ((CloudTrack) -> Unit)? = null,
    favoriteKeys: Set<String> = emptySet(),
    onBeginScratch: () -> Unit = {},
    onUpdateScratch: (Long, Float) -> Unit = { _, _ -> },
    onEndScratch: (Boolean?) -> Unit = {},
    onTonearmLift: () -> Unit = {},
    onTonearmDrop: (Float, Boolean) -> Unit = { _, _ -> },
    onVinylRpmChanged: (Float) -> Unit = {},
    onToast: (String, Boolean) -> Unit
) {
    val track = state.currentTrack ?: return
    val cfg = LocalAuraVisualConfig.current
    val palette = cfg.palette
    val context = LocalContext.current
    var showOptionsSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var dismissDragY by remember { mutableFloatStateOf(0f) }
    var artDragX by remember { mutableFloatStateOf(0f) }
    var previousSkinBeforeLyrics by remember { mutableStateOf(PlayerSkinId.VINYL) }

    val onSharePoster: () -> Unit = {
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
    }

    val playerForeground = Color.White
    val playerMuted = Color.White.copy(alpha = 0.64f)

    BlurredArtworkBackdrop(
        artworkUrl = track.artworkUrl,
        isPlaying = state.isPlaying,
        blurIntensity = cfg.blurIntensity,
        modifier = Modifier.graphicsLayer {
            translationY = dismissDragY.coerceAtLeast(0f)
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Mochy-style swipe-down drag pill handle
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    if (dismissDragY > 180f) onDismiss()
                                    dismissDragY = 0f
                                },
                                onDragCancel = { dismissDragY = 0f },
                                onVerticalDrag = { _, dragAmount ->
                                    if (dragAmount > 0f || dismissDragY > 0f) {
                                        dismissDragY = (dismissDragY + dragAmount).coerceAtLeast(0f)
                                    }
                                }
                            )
                        }
                        .padding(top = 10.dp, bottom = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(playerForeground.copy(alpha = 0.28f))
                    )
                }

                // Minimal Mochy 3-element Top Bar (no clutter!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_player_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Minimize player",
                            tint = playerForeground,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (state.sleepTimerRemainingSec > 0) {
                                "SLEEP ${state.sleepTimerRemainingSec / 60}:${(state.sleepTimerRemainingSec % 60).toString().padStart(2, '0')}"
                            } else {
                                "NOW PLAYING"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 1.4.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = playerMuted
                        )
                        Text(
                            text = track.album.ifBlank { activeSkin.displayName },
                            style = MaterialTheme.typography.labelMedium,
                            color = playerForeground.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { showOptionsSheet = true },
                        modifier = Modifier.testTag("player_options_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "Skins and options",
                            tint = playerForeground,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

            // Main skin canvas with Mochy horizontal swipe next/prev gestures
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .graphicsLayer {
                        if (activeSkin == PlayerSkinId.GLASS || activeSkin == PlayerSkinId.POSTER) {
                            translationX = artDragX * 0.4f
                        }
                    }
                    .pointerInput(track.streamOrUri, activeSkin) {
                        if (activeSkin == PlayerSkinId.KARAOKE || activeSkin == PlayerSkinId.IPOD || activeSkin == PlayerSkinId.VINYL) return@pointerInput
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                when {
                                    artDragX < -130f -> onNext()
                                    artDragX > 130f -> onPrevious()
                                }
                                artDragX = 0f
                            },
                            onDragCancel = { artDragX = 0f },
                            onHorizontalDrag = { _, dragAmount ->
                                artDragX = (artDragX + dragAmount).coerceIn(-260f, 260f)
                            }
                        )
                    }
            ) {
                AnimatedContent(targetState = activeSkin, label = "skin") { skin ->
                    when (skin) {
                        PlayerSkinId.GLASS -> GlassPlayerContent(track, state)
                        PlayerSkinId.VINYL -> DjVinylTurntableSkin(
                            track = track,
                            state = state,
                            onBeginScratch = onBeginScratch,
                            onUpdateScratch = onUpdateScratch,
                            onEndScratch = onEndScratch,
                            onTonearmLift = onTonearmLift,
                            onTonearmDrop = onTonearmDrop,
                            onRpmChanged = onVinylRpmChanged
                        )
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
                        .padding(horizontal = 24.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = playerForeground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodyLarge,
                            color = playerMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (onAddToPlaylist != null) {
                        IconButton(
                            onClick = { onAddToPlaylist(track) },
                            modifier = Modifier.testTag("player_add_playlist_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                contentDescription = "Add to playlist",
                                tint = playerMuted,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }
                    IconButton(onClick = { onToggleFavorite(track) }) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorite track",
                            tint = if (isFavorite) Color(0xFFFF4D6D) else playerForeground,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            // Sleek white-on-blur Scrubber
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
                        thumbColor = playerForeground,
                        activeTrackColor = playerForeground,
                        inactiveTrackColor = playerForeground.copy(alpha = 0.22f)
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
                        color = playerMuted
                    )
                    Text(
                        text = track.source.lowercase().replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.labelSmall,
                        color = playerMuted.copy(alpha = 0.55f)
                    )
                    Text(
                        text = formatDurationMs(state.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = playerMuted
                    )
                }
            }

            // Transport controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (state.shuffleEnabled) playerForeground else playerMuted.copy(alpha = 0.55f),
                        modifier = Modifier.size(23.dp)
                    )
                }
                IconButton(onClick = onPrevious) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous track",
                        tint = playerForeground,
                        modifier = Modifier.size(36.dp)
                    )
                }
                SonicPulseAura(isPlaying = state.isPlaying, size = 90.dp, color = playerForeground) {
                    Surface(
                        shape = CircleShape,
                        color = playerForeground,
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
                                    color = Color.Black,
                                    strokeWidth = 3.dp
                                )
                            } else {
                                Icon(
                                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                                    tint = Color.Black,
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
                        tint = playerForeground,
                        modifier = Modifier.size(36.dp)
                    )
                }
                IconButton(onClick = onCycleRepeat) {
                    Icon(
                        imageVector = if (state.repeatMode == RepeatModeState.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Repeat mode",
                        tint = if (state.repeatMode != RepeatModeState.OFF) playerForeground else playerMuted.copy(alpha = 0.55f),
                        modifier = Modifier.size(23.dp)
                    )
                }
            }

            // Minimal Mochy Bottom Utility Dock: Lyrics | EQ | Skins | Queue | Share
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 12.dp, top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (activeSkin == PlayerSkinId.KARAOKE) {
                            onSelectSkin(previousSkinBeforeLyrics)
                        } else {
                            previousSkinBeforeLyrics = activeSkin
                            onSelectSkin(PlayerSkinId.KARAOKE)
                        }
                    },
                    modifier = Modifier.testTag("player_lyrics_toggle_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = "Toggle synced lyrics",
                        tint = if (activeSkin == PlayerSkinId.KARAOKE) playerForeground else playerMuted,
                        modifier = Modifier.size(21.dp)
                    )
                }
                IconButton(
                    onClick = onOpenAudioLab,
                    modifier = Modifier.testTag("player_eq_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Equalizer,
                        contentDescription = "Audio EQ",
                        tint = playerMuted,
                        modifier = Modifier.size(21.dp)
                    )
                }
                IconButton(
                    onClick = { showOptionsSheet = true },
                    modifier = Modifier.testTag("player_skins_dock_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = "Switch player skin",
                        tint = if (activeSkin != PlayerSkinId.GLASS && activeSkin != PlayerSkinId.KARAOKE) playerForeground else playerMuted,
                        modifier = Modifier.size(21.dp)
                    )
                }
                IconButton(
                    onClick = { showQueueSheet = true },
                    modifier = Modifier.testTag("open_queue_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Up next queue",
                        tint = playerMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(
                    onClick = onSharePoster,
                    modifier = Modifier.testTag("share_lyric_card_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share lyric poster card",
                        tint = playerMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        }

        // Mochy Skins & Sleep Timer Bottom Sheet
        if (showOptionsSheet) {
            ModalBottomSheet(
                onDismissRequest = { showOptionsSheet = false },
                containerColor = Color(0xFF121216)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Player style",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlayerSkinId.entries.chunked(3).forEach { rowSkins ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowSkins.forEach { skin ->
                                    val selected = skin == activeSkin
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.08f),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                onSelectSkin(skin)
                                                showOptionsSheet = false
                                            }
                                            .testTag("player_skin_${skin.name.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = Color.Black,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                            }
                                            Text(
                                                text = skin.displayName,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) Color.Black else Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                repeat(3 - rowSkins.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Sleep timer",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0 to "Off", 10 to "10m", 20 to "20m", 30 to "30m", 60 to "60m").forEach { (mins, label) ->
                            val isSelected = mins == 0 && state.sleepTimerRemainingSec == 0
                            Surface(
                                shape = CircleShape,
                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.10f),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        onSetSleepTimer(mins)
                                        showOptionsSheet = false
                                        onToast(
                                            if (mins == 0) "Sleep timer cleared" else "Sleep timer set for $mins min",
                                            false
                                        )
                                    }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.Black else Color.White,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                )
                            }
                        }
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Up Next (${state.queue.size})", style = MaterialTheme.typography.titleLarge, color = palette.onSurface)
                        if (state.queue.size > 1) {
                            Surface(
                                shape = CircleShape,
                                color = palette.surfaceVariant,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onClearUpcomingQueue() }
                                    .testTag("clear_queue_button")
                            ) {
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.mutedText,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    if (state.queue.isEmpty()) {
                        Text("Play a playlist or trending mix to fill your queue.", style = MaterialTheme.typography.bodyMedium, color = palette.mutedText)
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(320.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemsIndexed(state.queue) { _, qTrack ->
                                val isCur = qTrack.streamOrUri == track.streamOrUri
                                val liked = qTrack.favorite || qTrack.streamOrUri in favoriteKeys || (qTrack.externalId.isNotBlank() && qTrack.externalId in favoriteKeys)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TrackRow(
                                        track = qTrack,
                                        isCurrent = isCur,
                                        isPlaying = state.isPlaying,
                                        onPlay = {
                                            onPlayQueueTrack(qTrack, state.queue)
                                            showQueueSheet = false
                                        },
                                        onToggleFavorite = { onToggleFavorite(qTrack) },
                                        isFavoriteOverride = liked,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!isCur) {
                                        IconButton(onClick = { onRemoveFromQueue(qTrack) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Remove from queue",
                                                tint = palette.mutedText,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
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
    val artScale by animateFloatAsState(
        targetValue = if (state.isPlaying) 1.0f else 0.90f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessLow),
        label = "mochy_art_scale"
    )
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.Transparent,
            shadowElevation = 28.dp,
            modifier = Modifier.graphicsLayer {
                scaleX = artScale
                scaleY = artScale
            }
        ) {
            TrackArtwork(
                artworkUrl = track.artworkUrl,
                contentDescription = track.title,
                size = 316.dp,
                cornerRadiusDp = 24
            )
        }
        Spacer(Modifier.height(22.dp))
        val line = state.lyrics.getOrNull(state.activeLyricIndex)?.text
        if (!line.isNullOrBlank()) {
            Text(
                text = line,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.72f),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        } else {
            VfxWaveformVisualizer(
                isPlaying = state.isPlaying,
                barCount = 14,
                height = 18.dp,
                barWidth = 2.5.dp,
                color = Color.White,
                secondaryColor = Color.White.copy(alpha = 0.35f)
            )
        }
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
            Icon(Icons.Rounded.AutoAwesome, "AI Translate", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
            listOf("Hindi", "English", "Romanize", "Meaning").forEach { lang ->
                FilterChip(
                    selected = false,
                    onClick = { onTranslate(lang) },
                    label = { Text(lang, style = MaterialTheme.typography.labelSmall, color = Color.White) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.White.copy(alpha = 0.12f),
                        labelColor = Color.White
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = false,
                        borderColor = Color.White.copy(alpha = 0.16f)
                    )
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
                        CircularProgressIndicator(color = Color.White)
                        Spacer(Modifier.height(10.dp))
                        Text("Fetching live synced lyrics from LRCLib…", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.68f))
                    }
                }
            }
            state.lyrics.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val msg = (lyricsState as? UiState.Error)?.message ?: "Play any track to sync live lyrics."
                    Text(msg, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.70f), textAlign = TextAlign.Center)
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
                        val distance = kotlin.math.abs(index - state.activeLyricIndex.coerceAtLeast(0))
                        val targetAlpha = when {
                            isActive -> 1f
                            distance == 1 -> 0.58f
                            distance == 2 -> 0.36f
                            else -> 0.22f
                        }
                        val lineAlpha by animateFloatAsState(
                            targetValue = targetAlpha,
                            animationSpec = tween(220),
                            label = "lyric_alpha"
                        )
                        val lineScale by animateFloatAsState(
                            targetValue = if (isActive) 1.03f else 0.98f,
                            animationSpec = tween(220),
                            label = "lyric_scale"
                        )
                        val lineColor by animateColorAsState(
                            targetValue = Color.White,
                            animationSpec = tween(220),
                            label = "lyric_color"
                        )
                        Text(
                            text = line.text,
                            fontSize = ((if (isActive) 24 else 19) * cfg.lyricScale).sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            lineHeight = ((if (isActive) 32 else 26) * cfg.lyricScale).sp,
                            color = lineColor.copy(alpha = lineAlpha),
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    scaleX = lineScale
                                    scaleY = lineScale
                                }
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
            color = Color.White
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = track.title,
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Text(
            text = track.artist,
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.68f)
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
