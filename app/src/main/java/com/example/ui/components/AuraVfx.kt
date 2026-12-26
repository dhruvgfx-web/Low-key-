package com.example.ui.components

import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalAuraVisualConfig
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Clean Mochy-style dark obsidian ambient backdrop.
 * Subtle vertical vignette and gentle atmospheric depth — zero loud rainbow blobs or clutter.
 */
@Composable
fun AuraVfxBackground(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    subtlePlayerWash: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val cfg = LocalAuraVisualConfig.current
    val palette = cfg.palette
    val washAlpha by animateFloatAsState(
        targetValue = when {
            subtlePlayerWash && isPlaying -> if (palette.isDark) 0.22f else 0.14f
            subtlePlayerWash -> if (palette.isDark) 0.14f else 0.08f
            else -> if (palette.isDark) 0.08f else 0.05f
        },
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "bg_wash"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .drawBehind {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@drawBehind
                val radius = size.maxDimension * 0.72f
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to palette.backgroundAlt.copy(alpha = if (palette.isDark) 0.65f else 0.45f),
                        0.45f to palette.background,
                        1f to palette.background
                    )
                )
                if (cfg.glowEnabled && washAlpha > 0.01f) {
                    val glowTint = if (palette.primary == Color.White) palette.secondary else palette.primary
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowTint.copy(alpha = washAlpha), Color.Transparent),
                            center = Offset(w * 0.5f, h * (if (subtlePlayerWash) 0.26f else 0.0f)),
                            radius = radius.coerceAtLeast(1f)
                        ),
                        center = Offset(w * 0.5f, h * (if (subtlePlayerWash) 0.26f else 0.0f)),
                        radius = radius.coerceAtLeast(1f)
                    )
                }
            },
        content = content
    )
}

/**
 * Mochy-style full-screen softly blurred album-art atmospheric backdrop for Now Playing.
 * Gracefully degrades to a soft tinted vignette on Android < 12 where RenderEffect blur is unavailable.
 */
@Composable
fun BlurredArtworkBackdrop(
    artworkUrl: String,
    isPlaying: Boolean,
    blurIntensity: Float = 0.72f,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalAuraVisualConfig.current.palette
    val dimAlpha by animateFloatAsState(
        targetValue = if (isPlaying) 0.56f else 0.72f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "art_backdrop_dim"
    )
    val context = androidx.compose.ui.platform.LocalContext.current
    val isPreview = androidx.compose.ui.platform.LocalInspectionMode.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        if (!isPreview && artworkUrl.startsWith("http")) {
            val req = remember(artworkUrl) {
                coil.request.ImageRequest.Builder(context)
                    .data(artworkUrl)
                    .size(160, 160)
                    .crossfade(320)
                    .memoryCachePolicy(coil.request.CachePolicy.ENABLED)
                    .diskCachePolicy(coil.request.CachePolicy.ENABLED)
                    .build()
            }
            val blurRadius = (16f + blurIntensity * 22f).dp
            coil.compose.AsyncImage(
                model = req,
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.24f
                        scaleY = 1.24f
                        alpha = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) 0.62f else 0.28f
                    }
                    .then(
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                            Modifier.drawWithBlurSafe(blurRadius)
                        } else {
                            Modifier
                        }
                    )
            )
        } else {
            // Subtle bundled artwork ambient wash when local track / offline / preview
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(com.example.R.drawable.img_default_cover),
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.24f
                        scaleY = 1.24f
                        alpha = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) 0.42f else 0.20f
                    }
                    .then(
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                            Modifier.drawWithBlurSafe(28.dp)
                        } else {
                            Modifier
                        }
                    )
            )
        }

        // Deep cinematic OLED scrim so white typography & controls always pop cleanly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = dimAlpha * 0.72f),
                        0.45f to Color.Black.copy(alpha = dimAlpha),
                        0.82f to Color.Black.copy(alpha = (dimAlpha + 0.22f).coerceAtMost(0.92f)),
                        1.0f to Color.Black.copy(alpha = 0.96f)
                    )
                )
        )

        content()
    }
}

private fun Modifier.drawWithBlurSafe(radius: Dp): Modifier =
    this.graphicsLayer {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            val px = radius.toPx().coerceAtLeast(1f)
            renderEffect = android.graphics.RenderEffect.createBlurEffect(
                px,
                px,
                android.graphics.Shader.TileMode.CLAMP
            ).asComposeRenderEffect()
        }
        clip = false
    }

/**
 * Refined Mochy-style frosted dark glass card with crisp hairline border and
 * buttery spring press physics. Clean, minimal, zero distracting rainbow sweep.
 */
@Composable
fun AuraMotionCard(
    modifier: Modifier = Modifier,
    containerColor: Color = LocalAuraVisualConfig.current.palette.surface,
    accentBorder: Boolean = false,
    shimmerBorder: Boolean = false,
    sheenSweep: Boolean = false,
    enableTilt: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val cfg = LocalAuraVisualConfig.current
    val palette = cfg.palette
    val shape = RoundedCornerShape(cfg.cornerRadiusDp.coerceIn(10, 22).dp)

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.978f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
        label = "card_scale"
    )

    val border = remember(palette, accentBorder, shimmerBorder, palette.harshBorders) {
        when {
            accentBorder || shimmerBorder -> BorderStroke(
                width = 1.dp,
                color = palette.primary.copy(alpha = if (palette.isDark) 0.34f else 0.5f)
            )
            palette.harshBorders -> BorderStroke(1.dp, palette.borderColor.copy(alpha = 0.65f))
            else -> BorderStroke(0.8.dp, palette.borderColor)
        }
    }

    val layerMod = modifier.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }

    val clickMod = if (onClick != null) {
        layerMod
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = palette.onSurface.copy(alpha = 0.14f)),
                onClick = onClick
            )
    } else {
        layerMod
    }

    Surface(
        modifier = clickMod,
        shape = shape,
        color = containerColor.copy(alpha = if (palette.isDark) 0.92f else 0.96f),
        border = border,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        content = content
    )
}

/**
 * Subtle fast entrance transition for Mochy-style feed sections.
 */
@Composable
fun StaggeredVfxEntry(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((index.coerceAtMost(5) * 32L))
        visible = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "stagger_alpha"
    )
    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 14f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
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
 * Minimal single-Canvas waveform visualizer (zero per-frame recompositions).
 */
@Composable
fun VfxWaveformVisualizer(
    isPlaying: Boolean,
    barCount: Int = 18,
    height: Dp = 24.dp,
    barWidth: Dp = 2.5.dp,
    color: Color = LocalAuraVisualConfig.current.palette.primary,
    secondaryColor: Color = LocalAuraVisualConfig.current.palette.mutedText,
    modifier: Modifier = Modifier
) {
    val tAnim = remember { Animatable(0f) }
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            while (true) {
                tAnim.snapTo(0f)
                tAnim.animateTo(
                    targetValue = (2f * PI).toFloat(),
                    animationSpec = tween(durationMillis = 1600, easing = LinearEasing)
                )
            }
        }
    }
    val totalWidth = (barWidth * barCount) + (3.dp * (barCount - 1).coerceAtLeast(0))
    Canvas(
        modifier = modifier
            .width(totalWidth)
            .height(height)
    ) {
        if (barCount <= 0 || size.height <= 0f) return@Canvas
        val barPx = barWidth.toPx()
        val gapPx = 3.dp.toPx()
        val t = tAnim.value
        for (i in 0 until barCount) {
            val wave = if (isPlaying) {
                val s = sin(t + i * 0.55f) * 0.5f + 0.5f
                val s2 = cos(t * 1.5f - i * 0.35f) * 0.5f + 0.5f
                (0.20f + (s * 0.52f + s2 * 0.28f)).coerceIn(0.16f, 1f)
            } else {
                0.22f + (sin(i * 0.7f) * 0.5f + 0.5f) * 0.24f
            }
            val barH = (size.height * wave).coerceAtLeast(barPx)
            val x = i * (barPx + gapPx)
            val top = (size.height - barH) / 2f
            drawRoundRect(
                color = if (isPlaying) color.copy(alpha = 0.88f) else secondaryColor.copy(alpha = 0.55f),
                topLeft = Offset(x, top),
                size = Size(barPx, barH),
                cornerRadius = CornerRadius(barPx / 2f, barPx / 2f)
            )
        }
    }
}

/**
 * Clean minimal subtle ring around the main play CTA button.
 */
@Composable
fun SonicPulseAura(
    isPlaying: Boolean,
    size: Dp,
    color: Color = LocalAuraVisualConfig.current.palette.primary,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (isPlaying) {
            val inf = rememberInfiniteTransition(label = "sonic_pulse")
            val pulse by inf.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "pulse_ring"
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseR = this.size.minDimension * 0.38f
                val expand = this.size.minDimension * 0.12f
                drawCircle(
                    color = color.copy(alpha = (1f - pulse) * 0.18f),
                    radius = baseR + pulse * expand,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }
        content()
    }
}

/**
 * Clean minimal monochrome/accent EQ curve visualizer for Audio Lab DSP.
 */
@Composable
fun LiveEqCurveCanvas(
    bandLevelsMb: List<Long>,
    bassBoostStrength: Long,
    spatial8dEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalAuraVisualConfig.current.palette
    val norm = List(5) { idx ->
        ((bandLevelsMb.getOrNull(idx) ?: 0L).toFloat() / 1500f).coerceIn(-1f, 1f)
    }
    val bassLift = (bassBoostStrength.toFloat() / 1000f).coerceIn(0f, 1f) * 0.25f

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val midY = h * 0.52f
        val maxAmp = h * 0.34f

        drawLine(
            color = palette.borderColor,
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = palette.borderColor.copy(alpha = 0.5f),
            start = Offset(0f, h * 0.22f),
            end = Offset(w, h * 0.22f),
            strokeWidth = 0.75.dp.toPx()
        )
        drawLine(
            color = palette.borderColor.copy(alpha = 0.5f),
            start = Offset(0f, h * 0.82f),
            end = Offset(w, h * 0.82f),
            strokeWidth = 0.75.dp.toPx()
        )

        val pts = norm.mapIndexed { idx, v ->
            val x = (w / 4f) * idx
            val extra = if (idx == 0) bassLift else 0f
            Offset(x, midY - ((v + extra).coerceIn(-1.1f, 1.1f) * maxAmp))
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
                    palette.primary.copy(alpha = if (spatial8dEnabled) 0.24f else 0.16f),
                    Color.Transparent
                )
            )
        )
        drawPath(
            path = linePath,
            color = palette.primary,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )

        pts.forEach { pt ->
            drawCircle(color = palette.primary, radius = 4.dp.toPx(), center = pt)
            drawCircle(color = palette.background, radius = 1.6.dp.toPx(), center = pt)
        }
    }
}
