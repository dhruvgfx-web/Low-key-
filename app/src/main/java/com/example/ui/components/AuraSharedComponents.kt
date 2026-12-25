package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.media.PlaybackUiState
import com.example.model.CloudTrack
import com.example.ui.theme.LocalAuraVisualConfig
import java.util.Locale

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

@Composable
fun AuraCard(
    modifier: Modifier = Modifier,
    containerColor: Color = LocalAuraVisualConfig.current.palette.surface,
    accentBorder: Boolean = false,
    shimmerBorder: Boolean = false,
    sheenSweep: Boolean = false,
    enableTilt: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    AuraMotionCard(
        modifier = modifier,
        containerColor = containerColor,
        accentBorder = accentBorder,
        shimmerBorder = shimmerBorder,
        sheenSweep = sheenSweep,
        enableTilt = enableTilt,
        onClick = onClick,
        content = content
    )
}

@Composable
fun TrackArtwork(
    artworkUrl: String,
    contentDescription: String,
    size: Dp? = 52.dp,
    cornerRadiusDp: Int? = null,
    modifier: Modifier = Modifier
) {
    val cfg = LocalAuraVisualConfig.current
    val radius = (cornerRadiusDp ?: (cfg.cornerRadiusDp * 0.65f).toInt()).dp
    val fallbackPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_default_cover) else null
    val model: Any = artworkUrl.takeIf { it.startsWith("http") } ?: R.drawable.img_default_cover

    val sizeMod = if (size != null) modifier.size(size) else modifier.aspectRatio(1f)
    AsyncImage(
        model = model,
        contentDescription = contentDescription,
        placeholder = fallbackPainter,
        error = painterResource(R.drawable.img_default_cover),
        contentScale = ContentScale.Crop,
        modifier = sizeMod.clip(RoundedCornerShape(radius))
    )
}

@Composable
fun AnimatedEqualizerBars(
    isPlaying: Boolean,
    color: Color = LocalAuraVisualConfig.current.palette.primary,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "eq")
    val b1 by transition.animateFloat(
        initialValue = 0.25f, targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "b1"
    )
    val b2 by transition.animateFloat(
        initialValue = 0.9f, targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(360, easing = LinearEasing), RepeatMode.Reverse),
        label = "b2"
    )
    val b3 by transition.animateFloat(
        initialValue = 0.4f, targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse),
        label = "b3"
    )
    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        listOf(
            if (isPlaying) b1 else 0.3f,
            if (isPlaying) b2 else 0.5f,
            if (isPlaying) b3 else 0.25f
        ).forEach { frac ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight(frac)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}

@Composable
fun TrackRow(
    track: CloudTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAuraVisualConfig.current.palette
    AuraCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("track_row_${track.externalId.ifBlank { track.title }}"),
        accentBorder = isCurrent,
        containerColor = if (isCurrent) palette.surfaceVariant else palette.surface,
        onClick = onPlay
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center) {
                TrackArtwork(
                    artworkUrl = track.artworkUrl,
                    contentDescription = "${track.title} cover art",
                    size = 52.dp
                )
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape((LocalAuraVisualConfig.current.cornerRadiusDp * 0.65f).dp))
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedEqualizerBars(isPlaying = isPlaying, color = palette.primary)
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isCurrent) palette.primary else palette.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = palette.primary.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = track.source,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }
            if (track.durationMs > 0L) {
                Text(
                    text = formatDurationMs(track.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedText,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (track.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (track.favorite) "Remove favorite" else "Add favorite",
                    tint = if (track.favorite) palette.tertiary else palette.mutedText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun MiniPlayerBar(
    state: PlaybackUiState,
    onExpand: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = state.currentTrack ?: return
    val cfg = LocalAuraVisualConfig.current
    val palette = cfg.palette
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    AuraMotionCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("mini_player_bar"),
        containerColor = palette.surfaceVariant,
        shimmerBorder = state.isPlaying,
        accentBorder = !state.isPlaying,
        enableTilt = true,
        onClick = onExpand
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                palette.primary.copy(alpha = 0.16f),
                                Color.Transparent,
                                palette.secondary.copy(alpha = 0.12f)
                            )
                        )
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(contentAlignment = Alignment.Center) {
                    TrackArtwork(
                        artworkUrl = track.artworkUrl,
                        contentDescription = "Now playing cover",
                        size = 46.dp
                    )
                    if (state.isPlaying) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape((cfg.cornerRadiusDp * 0.65f).dp))
                                .background(Color.Black.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedEqualizerBars(isPlaying = true, color = palette.secondary)
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = if (state.activeLyricIndex in state.lyrics.indices) {
                        state.lyrics[state.activeLyricIndex].text
                    } else track.artist
                    androidx.compose.animation.AnimatedContent(
                        targetState = subtitle,
                        label = "mini_lyric_crossfade"
                    ) { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (state.activeLyricIndex in state.lyrics.indices) palette.secondary else palette.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                SonicPulseAura(isPlaying = state.isPlaying, size = 48.dp, color = palette.primary) {
                    IconButton(
                        onClick = onTogglePlay,
                        modifier = Modifier.testTag("mini_player_play_pause")
                    ) {
                        if (state.isBuffering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = palette.primary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(palette.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                                    tint = palette.onPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
                IconButton(
                    onClick = onNext,
                    modifier = Modifier.testTag("mini_player_next")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next track",
                        tint = palette.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = palette.primary,
                trackColor = palette.borderColor.copy(alpha = 0.22f)
            )
        }
    }
}
