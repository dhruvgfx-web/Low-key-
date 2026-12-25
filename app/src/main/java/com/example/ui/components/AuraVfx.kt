package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalAuraVisualConfig
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class StardustParticle(
    val xFrac: Float,
    val yOffset: Float,
    val speed: Float,
    val radiusDp: Float,
    val alpha: Float,
    val colorSlot: Int
)

/**
 * Live ambient aurora/mesh VFX background with softly drifting radial glow orbs
 * and subtle floating particles. Intensifies smoothly when music is playing.
 */
@Composable
fun AuraVfxBackground(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val cfg = LocalAuraVisualConfig.current
    val palette = cfg.palette
    val glowStrength = if (cfg.glowEnabled) (0.35f + cfg.blurIntensity * 0.55f).coerceIn(0.25f, 0.9f) else 0.16f
    val intensityMultiplier by animateFloatAsState(
        targetValue = if (isPlaying) 1.28f else 0.92f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "bg_play_intensity"
    )

    val particles = remember {
        List(18) { i ->
            StardustParticle(
                xFrac = ((i * 37 + 11) % 100) / 100f,
                yOffset = ((i * 53 + 7) % 100) / 100f,
                speed = 0.55f + (i % 5) * 0.22f,
                radiusDp = 1.4f + (i % 4) * 0.85f,
                alpha = 0.14f + (i % 3) * 0.11f,
                colorSlot = i % 3
            )
        }
    }

    val infinite = rememberInfiniteTransition(label = "aura_vfx_bg")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bg_phase"
    )
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_drift"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .drawBehind {
                val w = size.width
                val h = size.height
                val minDim = size.minDimension.coerceAtLeast(1f)
                val alphaBase = (if (palette.isDark) 0.28f else 0.16f) * glowStrength * intensityMultiplier

                // Orb 1: Primary aurora sweep
                val o1 = Offset(
                    x = w * (0.22f + 0.16f * sin(phase)),
                    y = h * (0.14f + 0.08f * cos(phase * 0.9f))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.primary.copy(alpha = alphaBase), Color.Transparent),
                        center = o1,
                        radius = minDim * 0.95f
                    ),
                    center = o1,
                    radius = minDim * 0.95f
                )

                // Orb 2: Secondary kinetic sweep
                val o2 = Offset(
                    x = w * (0.82f + 0.12f * cos(phase * 1.1f)),
                    y = h * (0.42f + 0.14f * sin(phase * 0.8f))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.secondary.copy(alpha = alphaBase * 0.82f), Color.Transparent),
                        center = o2,
                        radius = minDim * 0.82f
                    ),
                    center = o2,
                    radius = minDim * 0.82f
                )

                // Orb 3: Tertiary velvet/horizon bloom
                val o3 = Offset(
                    x = w * (0.48f + 0.22f * sin(phase + 2.1f)),
                    y = h * (0.84f + 0.09f * cos(phase * 1.2f))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.tertiary.copy(alpha = alphaBase * 0.72f), Color.Transparent),
                        center = o3,
                        radius = minDim * 0.88f
                    ),
                    center = o3,
                    radius = minDim * 0.88f
                )

                // Subtle floating ambient stardust particles
                if (cfg.glowEnabled) {
                    particles.forEach { p ->
                        val py = ((p.yOffset - drift * p.speed) % 1f + 1f) % 1f
                        val px = (p.xFrac + sin(phase * p.speed + p.yOffset * 6f) * 0.025f).coerceIn(0f, 1f)
                        val pColor = when (p.colorSlot) {
                            0 -> palette.primary
                            1 -> palette.secondary
                            else -> palette.tertiary
                        }
                        val fade = sin(py * PI.toFloat()).coerceIn(0f, 1f)
                        drawCircle(
                            color = pColor.copy(alpha = p.alpha * fade * (if (isPlaying) 1.3f else 0.85f)),
                            radius = p.radiusDp.dp.toPx(),
                            center = Offset(px * w, py * h)
                        )
                    }
                }
            },
        content = content
    )
}

/**
 * Interactive hover + 3D perspective tilt + spring press physics + optional specular sheen sweep.
 * Gives every card flagship responsive tactile motion on both touchscreens and mouse/trackpad devices.
 */
@Composable
fun AuraMotionCard(
    modifier: Modifier = Modifier,
    containerColor: Color = LocalAuraVisualConfig.current.palette.surface,
    accentBorder: Boolean = false,
    shimmerBorder: Boolean = false,
    sheenSweep: Boolean = false,
    enableTilt: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val cfg = LocalAuraVisualConfig.current
    val palette = cfg.palette
    val shape = RoundedCornerShape(cfg.cornerRadiusDp.dp)

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var isHovered by remember { mutableStateOf(false) }
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }

    val scale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.968f
            isHovered -> 1.018f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "card_scale"
    )
    val rotX by animateFloatAsState(
        targetValue = if (enableTilt && (isHovered || isPressed)) tiltX else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "card_rotx"
    )
    val rotY by animateFloatAsState(
        targetValue = if (enableTilt && (isHovered || isPressed)) tiltY else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "card_roty"
    )
    val elevation by animateDpAsState(
        targetValue = when {
            isHovered && cfg.glowEnabled -> 14.dp
            accentBorder && cfg.glowEnabled -> 8.dp
            else -> 2.dp
        },
        animationSpec = tween(220),
        label = "card_elev"
    )

    val sweepProgress = if (shimmerBorder || sheenSweep || isHovered) {
        val inf = rememberInfiniteTransition(label = "card_sheen")
        val v by inf.animateFloat(
            initialValue = -0.5f,
            targetValue = 1.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "sheen_pos"
        )
        v
    } else -1f

    val border = when {
        shimmerBorder -> BorderStroke(
            width = 1.5.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    palette.primary.copy(alpha = 0.9f),
                    palette.secondary.copy(alpha = 0.85f),
                    palette.tertiary.copy(alpha = 0.85f),
                    palette.primary.copy(alpha = 0.9f)
                ),
                start = Offset(sweepProgress * 500f, 0f),
                end = Offset(sweepProgress * 500f + 420f, 360f)
            )
        )
        accentBorder || isHovered -> BorderStroke(
            width = if (isHovered) 1.6.dp else 1.4.dp,
            brush = Brush.linearGradient(
                listOf(palette.primary.copy(alpha = 0.95f), palette.secondary.copy(alpha = 0.6f))
            )
        )
        palette.harshBorders -> BorderStroke(1.dp, palette.borderColor.copy(alpha = 0.72f))
        else -> BorderStroke(1.dp, palette.borderColor.copy(alpha = 0.34f))
    }

    val motionMod = modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            rotationX = rotX
            rotationY = rotY
            cameraDistance = 14f * density
        }
        .pointerInput(enableTilt) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    val pos = event.changes.firstOrNull()?.position
                    when (event.type) {
                        PointerEventType.Enter -> isHovered = true
                        PointerEventType.Exit -> {
                            isHovered = false
                            tiltX = 0f
                            tiltY = 0f
                        }
                        PointerEventType.Move, PointerEventType.Press -> {
                            if (pos != null && size.width > 0 && size.height > 0) {
                                val nx = (pos.x / size.width - 0.5f).coerceIn(-0.5f, 0.5f)
                                val ny = (pos.y / size.height - 0.5f).coerceIn(-0.5f, 0.5f)
                                tiltY = nx * 7f
                                tiltX = -ny * 7f
                            }
                        }
                        PointerEventType.Release -> {
                            tiltX = 0f
                            tiltY = 0f
                        }
                        else -> Unit
                    }
                }
            }
        }
        .drawWithContent {
            drawContent()
            if ((sheenSweep || isHovered) && sweepProgress >= -0.4f) {
                val xStart = size.width * sweepProgress
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (palette.isDark) 0.09f else 0.22f),
                            Color.Transparent
                        ),
                        start = Offset(xStart - size.width * 0.25f, 0f),
                        end = Offset(xStart + size.width * 0.25f, size.height)
                    )
                )
            }
        }

    val surfaceAlpha = if (palette.isDark) 0.80f else 0.90f
    val clickMod = if (onClick != null) {
        motionMod
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = palette.primary),
                onClick = onClick
            )
    } else {
        motionMod
    }

    Surface(
        modifier = clickMod,
        shape = shape,
        color = containerColor.copy(alpha = surfaceAlpha),
        border = border,
        shadowElevation = elevation,
        tonalElevation = if (isHovered) 8.dp else 2.dp,
        content = content
    )
}

/**
 * Smooth staggered entrance animation for hero cards, rails, and feed sections.
 */
@Composable
fun StaggeredVfxEntry(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((index.coerceAtMost(6) * 42L))
        visible = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "stagger_alpha"
    )
    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 22f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "stagger_y"
    )
    Box(
        modifier = modifier.graphicsLayer {
            this.alpha = alpha
            translationY = offsetY * density
        }
    ) {
        content()
    }
}

/**
 * Multi-bar organic sine-wave audio visualizer used in Hero, Mini Player & Now Playing.
 */
@Composable
fun VfxWaveformVisualizer(
    isPlaying: Boolean,
    barCount: Int = 18,
    height: Dp = 26.dp,
    barWidth: Dp = 3.dp,
    color: Color = LocalAuraVisualConfig.current.palette.primary,
    secondaryColor: Color = LocalAuraVisualConfig.current.palette.secondary,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "vfx_wave")
    val t by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_t"
    )
    Row(
        modifier = modifier.height(height),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until barCount) {
            val wave = if (isPlaying) {
                val s = sin(t + i * 0.55f) * 0.5f + 0.5f
                val s2 = cos(t * 1.6f - i * 0.35f) * 0.5f + 0.5f
                (0.18f + (s * 0.52f + s2 * 0.3f)).coerceIn(0.15f, 1f)
            } else {
                (0.18f + (sin(i * 0.8f) * 0.5f + 0.5f) * 0.25f)
            }
            val barBrush = Brush.verticalGradient(listOf(secondaryColor, color))
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .fillMaxHeight(wave)
                    .clip(CircleShape)
                    .background(barBrush)
            )
        }
    }
}

/**
 * Animated concentric sonic pulse ring around a play CTA button while audio plays.
 */
@Composable
fun SonicPulseAura(
    isPlaying: Boolean,
    size: Dp,
    color: Color = LocalAuraVisualConfig.current.palette.primary,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val inf = rememberInfiniteTransition(label = "sonic_pulse")
    val pulse by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_ring"
    )
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (isPlaying) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseR = this.size.minDimension * 0.36f
                val expand = this.size.minDimension * 0.14f
                drawCircle(
                    color = color.copy(alpha = (1f - pulse) * 0.45f),
                    radius = baseR + pulse * expand,
                    style = Stroke(width = 3.dp.toPx())
                )
                val p2 = (pulse + 0.5f) % 1f
                drawCircle(
                    color = color.copy(alpha = (1f - p2) * 0.28f),
                    radius = baseR + p2 * expand,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }
        content()
    }
}

/**
 * Real-time smooth animated EQ frequency curve visualizer for Audio Lab DSP.
 */
@Composable
fun LiveEqCurveCanvas(
    bandLevelsMb: List<Long>,
    bassBoostStrength: Long,
    spatial8dEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalAuraVisualConfig.current.palette
    val inf = rememberInfiniteTransition(label = "eq_curve")
    val shimmer by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "eq_shimmer"
    )

    val norm = List(5) { idx ->
        ((bandLevelsMb.getOrNull(idx) ?: 0L).toFloat() / 1500f).coerceIn(-1f, 1f)
    }
    val bassLift = (bassBoostStrength.toFloat() / 1000f).coerceIn(0f, 1f) * 0.25f

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val midY = h * 0.52f
        val maxAmp = h * 0.34f

        // Subtle horizontal reference grid
        drawLine(
            color = palette.borderColor.copy(alpha = 0.28f),
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = palette.borderColor.copy(alpha = 0.14f),
            start = Offset(0f, h * 0.22f),
            end = Offset(w, h * 0.22f),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = palette.borderColor.copy(alpha = 0.14f),
            start = Offset(0f, h * 0.82f),
            end = Offset(w, h * 0.82f),
            strokeWidth = 1.dp.toPx()
        )

        val pts = norm.mapIndexed { idx, v ->
            val x = (w / 4f) * idx
            val extra = if (idx == 0) bassLift else 0f
            val breath = if (spatial8dEnabled) sin(shimmer + idx * 0.9f) * 0.08f else sin(shimmer * 0.5f + idx) * 0.02f
            Offset(x, midY - ((v + extra + breath).coerceIn(-1.15f, 1.15f) * maxAmp))
        }

        val linePath = Path().apply {
            moveTo(pts.first().x, pts.first().y)
            for (i in 0 until pts.size - 1) {
                val p0 = pts[i]
                val p1 = pts[i + 1]
                val cx = (p0.x + p1.x) / 2f
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }
        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    palette.primary.copy(alpha = 0.42f),
                    palette.secondary.copy(alpha = 0.14f),
                    Color.Transparent
                )
            )
        )
        drawPath(
            path = linePath,
            brush = Brush.horizontalGradient(listOf(palette.primary, palette.secondary, palette.tertiary)),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )

        pts.forEachIndexed { idx, pt ->
            drawCircle(
                color = if (idx % 2 == 0) palette.primary else palette.secondary,
                radius = 5.dp.toPx(),
                center = pt
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = 2.dp.toPx(),
                center = pt
            )
        }
    }
}
