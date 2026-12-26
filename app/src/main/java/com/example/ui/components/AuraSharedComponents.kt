package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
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
    enableTilt: Boolean = false,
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
    val radius = (cornerRadiusDp ?: 10).dp
    val fallbackPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_default_cover) else null
    val sizeMod = if (size != null) modifier.size(size) else modifier.aspectRatio(1f)
    if (!artworkUrl.startsWith("http")) {
        Image(
            painter = painterResource(R.drawable.img_default_cover),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = sizeMod.clip(RoundedCornerShape(radius))
        )
    } else {
        val context = LocalContext.current
        val density = androidx.compose.ui.platform.LocalDensity.current
        val targetPx = remember(size, density.density) {
            val dp = size ?: 180.dp
            with(density) { dp.roundToPx() }.coerceIn(96, 512)
        }
        val request = remember(artworkUrl, targetPx) {
            ImageRequest.Builder(context)
                .data(artworkUrl)
                .size(targetPx, targetPx)
                .memoryCachePolicy(coil.request.CachePolicy.ENABLED)
                .diskCachePolicy(coil.request.CachePolicy.ENABLED)
                .crossfade(160)
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            placeholder = fallbackPainter,
            error = painterResource(R.drawable.img_default_cover),
            contentScale = ContentScale.Crop,
            modifier = sizeMod.clip(RoundedCornerShape(radius))
        )
    }
}

@Composable
fun AnimatedEqualizerBars(
    isPlaying: Boolean,
    color: Color = LocalAuraVisualConfig.current.palette.primary,
    modifier: Modifier = Modifier
) {
    if (!isPlaying) {
        Canvas(
            modifier = modifier
                .width(13.dp)
                .height(15.dp)
        ) {
            val barW = 2.8.dp.toPx()
            val gap = 2.dp.toPx()
            val heights = floatArrayOf(0.30f, 0.55f, 0.28f)
            heights.forEachIndexed { i, frac ->
                val h = (size.height * frac).coerceAtLeast(barW)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(i * (barW + gap), size.height - h),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                )
            }
        }
        return
    }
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
    Canvas(
        modifier = modifier
            .width(13.dp)
            .height(15.dp)
    ) {
        val barW = 2.8.dp.toPx()
        val gap = 2.dp.toPx()
        val heights = floatArrayOf(b1, b2, b3)
        heights.forEachIndexed { i, frac ->
            val h = (size.height * frac).coerceAtLeast(barW)
            drawRoundRect(
                color = color,
                topLeft = Offset(i * (barW + gap), size.height - h),
                size = Size(barW, h),
                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
            )
        }
    }
}

/**
 * Clean Mochy-style song row: borderless dark surface, crisp square artwork,
 * tight title + muted artist, duration, and quiet favorite heart.
 */
@Composable
fun TrackRow(
    track: CloudTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    isFavoriteOverride: Boolean? = null,
    onAddToPlaylist: (() -> Unit)? = null
) {
    val palette = LocalAuraVisualConfig.current.palette
    val liked = isFavoriteOverride ?: track.favorite
    val rowBg = if (isCurrent) palette.surfaceVariant.copy(alpha = 0.72f) else Color.Transparent
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(rowBg)
            .clickable(onClick = onPlay)
            .padding(horizontal = 8.dp, vertical = 7.dp)
            .testTag("track_row_${track.externalId.ifBlank { track.title }}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(contentAlignment = Alignment.Center) {
            TrackArtwork(
                artworkUrl = track.artworkUrl,
                contentDescription = "${track.title} cover art",
                size = 50.dp,
                cornerRadiusDp = 9
            )
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color.Black.copy(alpha = 0.52f)),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedEqualizerBars(isPlaying = isPlaying, color = Color.White)
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                color = if (isCurrent) palette.primary else palette.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (track.source != "AUDIUS") {
                    Text(
                        text = "• ${track.source.lowercase().replaceFirstChar { it.uppercase() }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedText.copy(alpha = 0.72f)
                    )
                }
            }
        }
        if (track.durationMs > 0L) {
            Text(
                text = formatDurationMs(track.durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = palette.mutedText,
                modifier = Modifier.padding(end = 2.dp)
            )
        }
        if (onAddToPlaylist != null) {
            IconButton(onClick = onAddToPlaylist) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    contentDescription = "Add to playlist",
                    tint = palette.mutedText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        IconButton(onClick = onToggleFavorite) {
            Icon(
                imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (liked) "Remove favorite" else "Add favorite",
                tint = if (liked) palette.tertiary else palette.mutedText,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

/**
 * Exact Mochy-style floating frosted capsule Mini Player sitting above the bottom bar.
 */
@Composable
fun MiniPlayerBar(
    state: PlaybackUiState,
    onExpand: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    onPrevious: () -> Unit = {}
) {
    val track = state.currentTrack ?: return
    val palette = LocalAuraVisualConfig.current.palette
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    var dragX by remember { mutableFloatStateOf(0f) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .graphicsLayer { translationX = dragX * 0.35f }
            .pointerInput(track.streamOrUri) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        when {
                            dragX < -110f -> onNext()
                            dragX > 110f -> onPrevious()
                        }
                        dragX = 0f
                    },
                    onDragCancel = { dragX = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        dragX = (dragX + dragAmount).coerceIn(-220f, 220f)
                    }
                )
            }
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onExpand)
            .testTag("mini_player_bar"),
        shape = RoundedCornerShape(22.dp),
        color = palette.surface.copy(alpha = if (palette.isDark) 0.92f else 0.96f),
        border = BorderStroke(
            width = 0.8.dp,
            color = if (palette.isDark) Color.White.copy(alpha = 0.14f) else palette.borderColor
        ),
        shadowElevation = 4.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrackArtwork(
                    artworkUrl = track.artworkUrl,
                    contentDescription = "Now playing cover",
                    size = 42.dp,
                    cornerRadiusDp = 11
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = if (state.activeLyricIndex in state.lyrics.indices) {
                        state.lyrics[state.activeLyricIndex].text
                    } else track.artist
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onTogglePlay,
                    modifier = Modifier.testTag("mini_player_play_pause")
                ) {
                    if (state.isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(19.dp),
                            color = palette.onSurface,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            tint = palette.onSurface,
                            modifier = Modifier.size(26.dp)
                        )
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
                    .padding(horizontal = 16.dp)
                    .height(2.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = palette.primary,
                trackColor = palette.onSurface.copy(alpha = 0.12f)
            )
            Spacer(Modifier.height(3.dp))
        }
    }
}
