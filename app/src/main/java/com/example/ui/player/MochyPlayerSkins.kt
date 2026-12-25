package com.example.ui.player

import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.PlaybackUiState
import com.example.model.CloudTrack
import com.example.ui.components.TrackArtwork
import com.example.ui.components.VfxWaveformVisualizer
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.LocalAuraVisualConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Mochy-inspired Vinyl Wave turntable with spinning platter, realistic groove sheen,
 * and an animated mechanical tonearm that smoothly drops onto the record when playing.
 */
@Composable
fun VinylWaveTonearmSkin(track: CloudTrack, state: PlaybackUiState) {
    val palette = LocalAuraVisualConfig.current.palette
    val infinite = rememberInfiniteTransition(label = "vinyl_wave")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "vinyl_spin"
    )
    val armAngle by animateFloatAsState(
        targetValue = if (state.isPlaying) 24f else -8f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "tonearm_angle"
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(296.dp),
            contentAlignment = Alignment.Center
        ) {
            // Soft reactive ambient shadow glow under platter
            Box(
                modifier = Modifier
                    .size(282.dp)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                palette.primary.copy(alpha = if (state.isPlaying) 0.42f else 0.16f),
                                Color.Transparent
                            )
                        ),
                        CircleShape
                    )
            )
            // Platter & microgrooves
            Canvas(
                modifier = Modifier
                    .size(270.dp)
                    .rotate(if (state.isPlaying) spin else 0f)
            ) {
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)
                drawCircle(color = Color(0xFF0A0A0F), radius = radius, center = center)
                // Grooves
                for (r in listOf(0.95f, 0.89f, 0.83f, 0.77f, 0.71f, 0.65f, 0.59f, 0.53f)) {
                    drawCircle(
                        color = Color.White.copy(alpha = if (r == 0.83f || r == 0.65f) 0.12f else 0.06f),
                        radius = radius * r,
                        center = center,
                        style = Stroke(width = 1.6f)
                    )
                }
                // Rotating specular sheen wedges
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.16f),
                            Color.Transparent,
                            Color.White.copy(alpha = 0.12f),
                            Color.Transparent
                        )
                    ),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = true
                )
                drawCircle(
                    color = palette.primary.copy(alpha = 0.55f),
                    radius = radius * 0.98f,
                    center = center,
                    style = Stroke(width = 3.dp.toPx())
                )
            }
            // Spinning center album label
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .rotate(if (state.isPlaying) spin else 0f)
                    .clip(CircleShape)
            ) {
                TrackArtwork(
                    artworkUrl = track.artworkUrl,
                    contentDescription = "Vinyl label art",
                    size = 116.dp,
                    cornerRadiusDp = 60
                )
            }
            // Spindle pin
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(palette.background)
                    .align(Alignment.Center)
            )
            // Mechanical pivoting tonearm
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .size(width = 96.dp, height = 180.dp)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0.76f, 0.12f)
                        rotationZ = armAngle
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val pivot = Offset(size.width * 0.76f, size.height * 0.12f)
                    val elbow = Offset(size.width * 0.68f, size.height * 0.56f)
                    val head = Offset(size.width * 0.42f, size.height * 0.88f)
                    // Base gimbal
                    drawCircle(color = Color(0xFF2B2C38), radius = 16.dp.toPx(), center = pivot)
                    drawCircle(color = palette.secondary.copy(alpha = 0.85f), radius = 6.dp.toPx(), center = pivot)
                    // Arm tube
                    drawLine(
                        color = Color(0xFFD6D8E4),
                        start = pivot,
                        end = elbow,
                        strokeWidth = 4.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFFD6D8E4),
                        start = elbow,
                        end = head,
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    // Headshell cartridge
                    drawLine(
                        color = palette.primary,
                        start = head,
                        end = Offset(head.x - 10.dp.toPx(), head.y + 12.dp.toPx()),
                        strokeWidth = 8.dp.toPx(),
                        cap = StrokeCap.Square
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        VfxWaveformVisualizer(
            isPlaying = state.isPlaying,
            barCount = 14,
            height = 18.dp,
            barWidth = 3.dp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (state.isPlaying) "33⅓ RPM • VINYL WAVE ACTIVE" else "TONEARM PARKED • PAUSED",
            style = MaterialTheme.typography.labelLarge,
            color = palette.primary
        )
    }
}

/**
 * Mochy-inspired Cassette Queue retro tape deck with dual spinning spools,
 * dynamic track label paper, screws, and live magnetic tape window.
 */
@Composable
fun CassetteQueueSkin(track: CloudTrack, state: PlaybackUiState) {
    val palette = LocalAuraVisualConfig.current.palette
    val infinite = rememberInfiniteTransition(label = "cassette_reels")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "reel_spin"
    )
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0.35f

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp),
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF1A1B24),
            border = BorderStroke(2.dp, palette.primary.copy(alpha = 0.65f)),
            shadowElevation = 14.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF232534), Color(0xFF14151D))
                        )
                    )
                    .padding(16.dp)
            ) {
                // Corner screws
                listOf(
                    Alignment.TopStart, Alignment.TopEnd,
                    Alignment.BottomStart, Alignment.BottomEnd
                ).forEach { align ->
                    Box(
                        modifier = Modifier
                            .align(align)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF4A4D61))
                    )
                }

                // Printed cassette paper label
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.76f)
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    palette.primary.copy(alpha = 0.22f),
                                    palette.surfaceVariant
                                )
                            )
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("SIDE A • LOWKEY 90", style = MaterialTheme.typography.labelSmall, color = palette.primary, fontWeight = FontWeight.Bold)
                        Text(formatDurationMs(state.durationMs), style = MaterialTheme.typography.labelSmall, color = palette.mutedText)
                    }
                    Text(
                        text = track.title.uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    // Transparent dual-reel magnetic window
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(62.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0A0A0E))
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CassetteReel(angle = if (state.isPlaying) -spin else 0f, tapeThickness = 1f - progress * 0.6f, accent = palette.primary)
                            // Tape strip level indicator
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(10.dp)
                                    .padding(horizontal = 10.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color(0xFF2B221F))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(progress.coerceAtLeast(0.08f))
                                        .background(palette.primary)
                                )
                            }
                            CassetteReel(angle = if (state.isPlaying) -spin else 0f, tapeThickness = 0.4f + progress * 0.6f, accent = palette.secondary)
                        }
                    }
                }

                // Bottom mechanical notch trapezoid indicator
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(0.55f)
                        .height(22.dp)
                        .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                        .background(Color(0xFF0D0E14)),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(4) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(palette.primary.copy(alpha = 0.45f)))
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = if (state.isPlaying) "HI-BIAS CHROME • PLAYING" else "CASSETTE PAUSED",
            style = MaterialTheme.typography.labelLarge,
            color = palette.secondary
        )
        Text(
            text = "${track.artist} • ${(progress * 100).toInt()}% spooled",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.mutedText
        )
    }
}

@Composable
private fun CassetteReel(angle: Float, tapeThickness: Float, accent: Color) {
    Canvas(modifier = Modifier.size(44.dp)) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val outerR = size.minDimension * 0.48f * (0.72f + tapeThickness * 0.28f)
        drawCircle(color = Color(0xFF3A2A24), radius = outerR, center = c)
        drawCircle(color = Color(0xFF14151D), radius = size.minDimension * 0.29f, center = c)
        rotate(angle, pivot = c) {
            for (i in 0 until 6) {
                val rad = (i * 60.0) * PI / 180.0
                val p1 = Offset(c.x + cos(rad).toFloat() * 5.dp.toPx(), c.y + sin(rad).toFloat() * 5.dp.toPx())
                val p2 = Offset(c.x + cos(rad).toFloat() * 12.dp.toPx(), c.y + sin(rad).toFloat() * 12.dp.toPx())
                drawLine(color = accent, start = p1, end = p2, strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        drawCircle(color = Color.White.copy(alpha = 0.8f), radius = 3.dp.toPx(), center = c)
    }
}

/**
 * Mochy-inspired CD Archive skin featuring a translucent jewel case spine
 * and a spinning iridescent holographic compact disc with rainbow light refraction.
 */
@Composable
fun CdArchiveSkin(track: CloudTrack, state: PlaybackUiState) {
    val palette = LocalAuraVisualConfig.current.palette
    val infinite = rememberInfiniteTransition(label = "cd_archive")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(7200, easing = LinearEasing), RepeatMode.Restart),
        label = "cd_spin"
    )
    val sheen by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4500, easing = LinearEasing), RepeatMode.Restart),
        label = "cd_sheen"
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Translucent jewel case
        Surface(
            modifier = Modifier.size(278.dp),
            shape = RoundedCornerShape(18.dp),
            color = Color.White.copy(alpha = 0.06f),
            border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.25f)),
            shadowElevation = 18.dp
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Ribbed hinge spine
                Column(
                    modifier = Modifier
                        .width(24.dp)
                        .fillMaxHeight()
                        .background(Color.White.copy(alpha = 0.10f))
                        .padding(vertical = 10.dp),
                    verticalArrangement = Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    repeat(10) {
                        Box(Modifier.width(12.dp).height(2.dp).background(Color.White.copy(alpha = 0.3f)))
                    }
                }
                // Holographic spinning disc
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(224.dp)
                            .rotate(if (state.isPlaying) sheen else 0f)
                    ) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val r = size.minDimension / 2f
                        drawCircle(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color(0xFFC8E7FF),
                                    Color(0xFFFFD1EC),
                                    Color(0xFFE6FFF0),
                                    Color(0xFFFFF4C2),
                                    Color(0xFFD9CCFF),
                                    Color(0xFFC8E7FF)
                                ),
                                center = c
                            ),
                            radius = r,
                            center = c
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.35f),
                            radius = r * 0.92f,
                            center = c,
                            style = Stroke(width = 2.dp.toPx())
                        )
                        drawCircle(color = Color.White.copy(alpha = 0.28f), radius = r * 0.38f, center = c)
                    }
                    // Inner spinning artwork ring
                    Box(
                        modifier = Modifier
                            .size(124.dp)
                            .rotate(if (state.isPlaying) spin else 0f)
                            .clip(CircleShape)
                    ) {
                        TrackArtwork(
                            artworkUrl = track.artworkUrl,
                            contentDescription = "CD cover art",
                            size = 124.dp,
                            cornerRadiusDp = 64
                        )
                    }
                    // Clear inner hub ring
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(palette.background.copy(alpha = 0.92f))
                    )
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.Transparent)
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "DIGITAL CD ARCHIVE • 16-BIT 44.1kHz",
            style = MaterialTheme.typography.labelLarge,
            color = palette.secondary
        )
    }
}

/**
 * Mochy-inspired Royal Flush playing-card skin wrapping album art
 * inside a luxury Ace card with corner suits and gentle floating tilt motion.
 */
@Composable
fun RoyalFlushSkin(track: CloudTrack, state: PlaybackUiState) {
    val palette = LocalAuraVisualConfig.current.palette
    val infinite = rememberInfiniteTransition(label = "royal_flush")
    val floatY by infinite.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "card_float_y"
    )
    val sway by infinite.animateFloat(
        initialValue = -1.8f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "card_sway"
    )

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        // Velvet card table emerald felt glow
        Box(
            modifier = Modifier
                .size(300.dp)
                .background(
                    Brush.radialGradient(
                        listOf(
                            Color(0xFF0E6B4F).copy(alpha = 0.45f),
                            palette.primary.copy(alpha = 0.16f),
                            Color.Transparent
                        )
                    ),
                    CircleShape
                )
        )
        // Playing card sleeve
        Surface(
            modifier = Modifier
                .width(244.dp)
                .height(332.dp)
                .graphicsLayer {
                    translationY = if (state.isPlaying) floatY else 0f
                    rotationZ = if (state.isPlaying) sway else -1f
                },
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFFFAF6EE),
            border = BorderStroke(2.5.dp, Color(0xFFD4AF37)),
            shadowElevation = 20.dp
        ) {
            Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                // Inner gilded frame
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF14171D).copy(alpha = 0.04f))
                        .padding(8.dp)
                ) {
                    // Top-left Ace mark
                    Column(
                        modifier = Modifier.align(Alignment.TopStart),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("A", fontSize = 20.sp, fontWeight = FontWeight.Black, color = Color(0xFF14141A))
                        Text("♠", fontSize = 18.sp, color = Color(0xFF14141A))
                    }
                    // Bottom-right Ace mark inverted
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .rotate(180f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("A", fontSize = 20.sp, fontWeight = FontWeight.Black, color = Color(0xFFB31E3B))
                        Text("♥", fontSize = 18.sp, color = Color(0xFFB31E3B))
                    }
                    // Center album artwork medallion
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(2.dp, Color(0xFFD4AF37)),
                            shadowElevation = 10.dp
                        ) {
                            TrackArtwork(
                                artworkUrl = track.artworkUrl,
                                contentDescription = track.title,
                                size = 152.dp,
                                cornerRadiusDp = 14
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF16161C),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "ROYAL FLUSH • ${track.source}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF8C6B14),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
