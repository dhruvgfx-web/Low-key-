package com.example.ui.player

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.PlaybackUiState
import com.example.model.CloudTrack
import com.example.ui.components.TrackArtwork
import com.example.ui.components.VfxWaveformVisualizer
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.LocalAuraVisualConfig
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

private const val ARM_PARK_DEG = -14f
private const val ARM_OUTER_GROOVE_DEG = 18f
private const val ARM_INNER_GROOVE_DEG = 41f
private const val RPM_33_DEG_PER_SEC = 200f
private const val RPM_45_DEG_PER_SEC = 270f
private const val SCRATCH_MS_PER_REV = 2800f

/**
 * Detailed interactive DJ vinyl turntable deck with:
 * - Anodized dark-metal chassis, hex bolts, and illuminated strobe dot rim
 * - Continuous delta-time platter inertia (spin-up torque, brake coast-down, flick momentum)
 * - Circular touch scratching with live pitch-bend and crackle SFX hooks
 * - Directly draggable S-shaped brushed aluminum tonearm (lift to pause, sweep to scrub, drop bounce, park)
 * - Hardware 33⅓ / 45 RPM toggle switch
 */
@Composable
fun DjVinylTurntableSkin(
    track: CloudTrack,
    state: PlaybackUiState,
    onBeginScratch: () -> Unit = {},
    onUpdateScratch: (deltaMs: Long, velocityRatio: Float) -> Unit = { _, _ -> },
    onEndScratch: (resumePlayback: Boolean?) -> Unit = {},
    onTonearmLift: () -> Unit = {},
    onTonearmDrop: (progress: Float, shouldPlay: Boolean) -> Unit = { _, _ -> },
    onRpmChanged: (multiplier: Float) -> Unit = {}
) {
    val palette = LocalAuraVisualConfig.current.palette
    val haptic = LocalHapticFeedback.current
    val strobeAccent = if (palette.primary == Color.White) Color(0xFFFF8C42) else palette.primary

    var is45Rpm by remember { mutableStateOf(false) }
    var platterAngleDeg by remember { mutableFloatStateOf(0f) }
    var angularVelocity by remember { mutableFloatStateOf(0f) }
    var isDraggingPlatter by remember { mutableStateOf(false) }
    var scratchVelocityRatio by remember { mutableFloatStateOf(0f) }

    var isDraggingArm by remember { mutableStateOf(false) }
    var dragArmAngle by remember { mutableFloatStateOf(ARM_PARK_DEG) }
    var isArmParked by remember { mutableStateOf(!state.isPlaying && state.positionMs == 0L) }
    var rpmClicks by remember { mutableIntStateOf(0) }

    val targetRpmDegPerSec = if (is45Rpm) RPM_45_DEG_PER_SEC else RPM_33_DEG_PER_SEC
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    // Automatically unpark arm whenever playback starts externally (play button / track switch)
    LaunchedEffect(state.isPlaying, track.streamOrUri) {
        if (state.isPlaying && !isDraggingArm) {
            isArmParked = false
        }
    }

    val latestIsPlaying by rememberUpdatedState(state.isPlaying)
    val latestIsDraggingPlatter by rememberUpdatedState(isDraggingPlatter)
    val latestIsDraggingArm by rememberUpdatedState(isDraggingArm)
    val latestTargetSpeed by rememberUpdatedState(targetRpmDegPerSec)

    // Physics loop runs ONLY while actively spinning, dragging, or coasting down — zero idle CPU burn
    LaunchedEffect(state.isPlaying, isDraggingPlatter, isDraggingArm, targetRpmDegPerSec) {
        if (isDraggingPlatter) return@LaunchedEffect
        val shouldSpin = state.isPlaying && !isDraggingArm
        if (!shouldSpin && abs(angularVelocity) < 0.5f) {
            angularVelocity = 0f
            return@LaunchedEffect
        }
        var lastFrameNs = 0L
        while (true) {
            var keepRunning = true
            withFrameNanos { frameNs ->
                if (lastFrameNs == 0L) {
                    lastFrameNs = frameNs
                    return@withFrameNanos
                }
                val dt = ((frameNs - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastFrameNs = frameNs

                if (!latestIsDraggingPlatter) {
                    val activeSpin = latestIsPlaying && !latestIsDraggingArm
                    val desired = if (activeSpin) latestTargetSpeed else 0f
                    val rate = if (activeSpin) {
                        if (abs(angularVelocity - desired) > 120f) 4.8f else 6.2f
                    } else {
                        4.2f
                    }
                    val alpha = 1f - exp(-rate * dt)
                    angularVelocity += (desired - angularVelocity) * alpha
                    if (abs(angularVelocity) < 0.4f && !activeSpin) {
                        angularVelocity = 0f
                        keepRunning = false
                    }
                    platterAngleDeg = (platterAngleDeg + angularVelocity * dt) % 360f
                } else {
                    keepRunning = false
                }
            }
            if (!keepRunning) break
        }
    }

    val latestEndScratch by rememberUpdatedState(onEndScratch)
    val latestRpmChanged by rememberUpdatedState(onRpmChanged)
    DisposableEffect(Unit) {
        onDispose {
            latestEndScratch(null)
            latestRpmChanged(1.0f)
        }
    }

    val autoArmAngle = when {
        isArmParked && !state.isPlaying -> ARM_PARK_DEG
        else -> ARM_OUTER_GROOVE_DEG + (ARM_INNER_GROOVE_DEG - ARM_OUTER_GROOVE_DEG) * progress
    }
    val targetArmAngle = if (isDraggingArm) dragArmAngle else autoArmAngle
    val animatedArmAngle by animateFloatAsState(
        targetValue = targetArmAngle,
        animationSpec = if (isDraggingArm) {
            spring(dampingRatio = 0.95f, stiffness = Spring.StiffnessHigh)
        } else {
            spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessLow)
        },
        label = "dj_tonearm_angle"
    )

    // Physical vertical lift (0 = needle resting in groove, 1 = lifted above platter)
    val targetLift = if (isDraggingArm || (isArmParked && !state.isPlaying)) 1f else 0f
    val armLift by animateFloatAsState(
        targetValue = targetLift,
        animationSpec = if (targetLift == 0f) {
            // Subtle damped needle-drop bounce onto the record
            spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMediumLow)
        } else {
            spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)
        },
        label = "dj_tonearm_lift"
    )

    val previewProgress = ((dragArmAngle - ARM_OUTER_GROOVE_DEG) / (ARM_INNER_GROOVE_DEG - ARM_OUTER_GROOVE_DEG))
        .coerceIn(0f, 1f)
    val isOverGrooves = dragArmAngle >= ARM_OUTER_GROOVE_DEG - 4f

    val statusLabel = when {
        isDraggingArm && isOverGrooves -> {
            val dropMs = (previewProgress * state.durationMs.coerceAtLeast(1L)).toLong()
            "DROP NEEDLE • ${formatDurationMs(dropMs)}"
        }
        isDraggingArm -> "PARK ARM ON CRADLE"
        isDraggingPlatter -> {
            val sign = if (scratchVelocityRatio >= 0f) "+" else ""
            String.format(Locale.US, "SCRATCH • %s%.1f×", sign, scratchVelocityRatio)
        }
        state.isPlaying -> "${if (is45Rpm) "45" else "33⅓"} RPM • SPINNING"
        isArmParked -> "TONEARM PARKED • DROP ARM"
        else -> "PAUSED • ${if (is45Rpm) "45" else "33⅓"} RPM"
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dj_vinyl_turntable"),
        contentAlignment = Alignment.Center
    ) {
        val showHint = maxHeight >= 310.dp
        val verticalChrome = 24.dp + 4.dp + 48.dp + if (showHint) 24.dp else 4.dp
        val stageHeight = (maxHeight - verticalChrome).coerceIn(120.dp, 276.dp)
        val compactChassisPad = if (maxHeight < 330.dp) 10.dp else 14.dp

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Anodized dark-metal DJ turntable deck chassis
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                shape = RoundedCornerShape(26.dp),
                color = Color(0xFF14151B),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                shadowElevation = 24.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF1C1E26),
                                    Color(0xFF121319),
                                    Color(0xFF0C0D11)
                                )
                            )
                        )
                        .padding(compactChassisPad)
                ) {
                    // 4 corner machined hex screws
                    listOf(
                        Alignment.TopStart,
                        Alignment.TopEnd,
                        Alignment.BottomStart,
                        Alignment.BottomEnd
                    ).forEach { corner ->
                        Canvas(
                            modifier = Modifier
                                .align(corner)
                                .size(10.dp)
                        ) {
                            val c = Offset(size.width / 2f, size.height / 2f)
                            drawCircle(color = Color(0xFF2B2E3B), radius = size.minDimension * 0.45f, center = c)
                            drawCircle(color = Color(0xFF565B70), radius = size.minDimension * 0.28f, center = c)
                            drawCircle(color = Color(0xFF14151B), radius = size.minDimension * 0.14f, center = c)
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Main Platter + Tonearm Stage
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(stageHeight)
                        ) {
                        val platterSize = minOf(maxWidth * 0.80f, maxHeight * 0.96f)
                        val armBoxW = (maxWidth * 0.36f).coerceAtLeast(108.dp)
                        val armBoxH = maxHeight * 0.88f

                        // Strobe glow halo anchored lower-left
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .align(Alignment.BottomStart)
                                .offset(x = (-14).dp, y = 8.dp)
                                .background(
                                    Brush.radialGradient(
                                        listOf(
                                            strobeAccent.copy(alpha = if (state.isPlaying || isDraggingPlatter) 0.45f else 0.12f),
                                            Color.Transparent
                                        )
                                    ),
                                    CircleShape
                                )
                        )

                        // Interactive Spinning Platter + Microgroove Disc
                        Box(
                            modifier = Modifier
                                .size(platterSize)
                                .align(Alignment.CenterStart)
                                .offset(x = 2.dp)
                                .semantics { contentDescription = "Spinning vinyl platter. Drag in a circle to scratch." }
                                .testTag("vinyl_platter_scratch_surface")
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val cx = size.width / 2f
                                        val cy = size.height / 2f
                                        val dx0 = down.position.x - cx
                                        val dy0 = down.position.y - cy
                                        val dist = hypot(dx0, dy0)
                                        val maxR = size.width * 0.50f
                                        if (dist > maxR) return@awaitEachGesture

                                        var prevAngleDeg = (atan2(dy0, dx0) * 180.0 / PI).toFloat()
                                        var prevEventTimeMs = down.uptimeMillis
                                        isDraggingPlatter = true
                                        scratchVelocityRatio = 0f
                                        angularVelocity = 0f
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onBeginScratch()
                                        down.consume()

                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!change.pressed) {
                                                change.consume()
                                                break
                                            }
                                            if (change.positionChange() != Offset.Zero) {
                                                val currAngleDeg = (atan2(change.position.y - cy, change.position.x - cx) * 180.0 / PI).toFloat()
                                                val deltaDeg = wrapAngleDelta(currAngleDeg - prevAngleDeg)
                                                val dtSec = ((change.uptimeMillis - prevEventTimeMs).coerceAtLeast(4L)) / 1000f
                                                prevAngleDeg = currAngleDeg
                                                prevEventTimeMs = change.uptimeMillis

                                                platterAngleDeg = (platterAngleDeg + deltaDeg) % 360f
                                                val instVel = (deltaDeg / dtSec).coerceIn(-760f, 760f)
                                                angularVelocity = instVel
                                                val velRatio = (instVel / latestTargetSpeed).coerceIn(-2.2f, 2.2f)
                                                scratchVelocityRatio = velRatio
                                                val deltaMs = ((deltaDeg / 360f) * SCRATCH_MS_PER_REV).toLong()
                                                onUpdateScratch(deltaMs, velRatio)
                                                change.consume()
                                            }
                                        }

                                        isDraggingPlatter = false
                                        scratchVelocityRatio = 0f
                                        onEndScratch(null)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            // Static outer machined platter well (drawn once, zero per-frame trig)
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val r = size.minDimension / 2f
                                val c = Offset(size.width / 2f, size.height / 2f)

                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(Color(0xFF050507), Color(0xFF1A1C24), Color(0xFF0B0C10)),
                                        center = c,
                                        radius = r
                                    ),
                                    radius = r,
                                    center = c
                                )
                                drawCircle(
                                    brush = Brush.linearGradient(
                                        listOf(Color(0xFF5D6274), Color(0xFF232530), Color(0xFF4F5466))
                                    ),
                                    radius = r * 0.985f,
                                    center = c,
                                    style = Stroke(width = 2.dp.toPx())
                                )
                            }

                            // GPU-rotated 72 precomputed strobe dots (0 trig calls per frame!)
                            val strobeUnitDirs = remember {
                                Array(72) { i ->
                                    val rad = i * 5.0 * PI / 180.0
                                    cos(rad).toFloat() to sin(rad).toFloat()
                                }
                            }
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { rotationZ = platterAngleDeg }
                            ) {
                                val r = size.minDimension / 2f
                                val c = Offset(size.width / 2f, size.height / 2f)
                                val dotRingR = r * 0.945f
                                val majorR = 1.9.dp.toPx()
                                val minorR = 1.25.dp.toPx()
                                val activeStrobe = state.isPlaying || isDraggingPlatter
                                for (i in 0 until 72) {
                                    val (ux, uy) = strobeUnitDirs[i]
                                    val dotColor = if (activeStrobe && i % 6 == 0) {
                                        strobeAccent.copy(alpha = 0.78f)
                                    } else {
                                        Color(0xFF6B7082).copy(alpha = if (i % 3 == 0) 0.90f else 0.52f)
                                    }
                                    drawCircle(
                                        color = dotColor,
                                        radius = if (i % 3 == 0) majorR else minorR,
                                        center = Offset(c.x + ux * dotRingR, c.y + uy * dotRingR)
                                    )
                                }
                            }

                            // Rotating deep black microgroove vinyl record
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize(0.89f)
                                    .graphicsLayer { rotationZ = platterAngleDeg }
                            ) {
                                val r = size.minDimension / 2f
                                val c = Offset(size.width / 2f, size.height / 2f)

                                drawCircle(color = Color(0xFF09090D), radius = r, center = c)
                                // Outer lip sheen
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.12f),
                                    radius = r * 0.99f,
                                    center = c,
                                    style = Stroke(width = 1.6.dp.toPx())
                                )
                                // 18 fine concentric microgrooves with subtle song-band separation
                                for (i in 0 until 18) {
                                    val frac = 0.96f - i * 0.029f
                                    val isBandBreak = i == 5 || i == 11 || i == 16
                                    drawCircle(
                                        color = Color.White.copy(
                                            alpha = when {
                                                isBandBreak -> 0.14f
                                                i % 2 == 0 -> 0.055f
                                                else -> 0.032f
                                            }
                                        ),
                                        radius = r * frac,
                                        center = c,
                                        style = Stroke(width = if (isBandBreak) 2.2f else 1.1f)
                                    )
                                }
                                // Rotating dual specular light wedges
                                drawCircle(
                                    brush = Brush.sweepGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.16f),
                                            Color.Transparent,
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.13f),
                                            Color.Transparent
                                        ),
                                        center = c
                                    ),
                                    radius = r * 0.97f,
                                    center = c
                                )
                                // Inner run-out glossy ring
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.10f),
                                    radius = r * 0.44f,
                                    center = c,
                                    style = Stroke(width = 1.dp.toPx())
                                )
                            }

                            // Rotating center album-art vinyl label
                            Box(
                                modifier = Modifier
                                    .size(platterSize * 0.36f)
                                    .graphicsLayer { rotationZ = platterAngleDeg }
                                    .clip(CircleShape)
                                    .background(Color(0xFF1A1B22)),
                                contentAlignment = Alignment.Center
                            ) {
                                TrackArtwork(
                                    artworkUrl = track.artworkUrl,
                                    contentDescription = "${track.title} vinyl center label",
                                    size = platterSize * 0.36f,
                                    cornerRadiusDp = 120
                                )
                                // Subtle glossy paper ring border
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawCircle(
                                        color = Color.White.copy(alpha = 0.30f),
                                        radius = size.minDimension / 2f - 1.5.dp.toPx(),
                                        style = Stroke(width = 1.5.dp.toPx())
                                    )
                                }
                            }

                            // Brushed steel center spindle pin
                            Canvas(modifier = Modifier.size(16.dp)) {
                                val c = Offset(size.width / 2f, size.height / 2f)
                                drawCircle(color = Color(0xFF181920), radius = size.minDimension * 0.50f, center = c)
                                drawCircle(
                                    brush = Brush.linearGradient(listOf(Color(0xFFF2F4F8), Color(0xFF6B7080))),
                                    radius = size.minDimension * 0.34f,
                                    center = c
                                )
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.85f),
                                    radius = size.minDimension * 0.12f,
                                    center = Offset(c.x - 1.5.dp.toPx(), c.y - 1.5.dp.toPx())
                                )
                            }
                        }

                        // Lower-left physical strobe illuminator tower
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 2.dp, bottom = 10.dp)
                                .size(width = 24.dp, height = 14.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF262834)),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 14.dp, height = 5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (state.isPlaying || isDraggingPlatter) strobeAccent else Color(0xFF424554)
                                    )
                            )
                        }

                        // Directly Draggable S-Shaped Brushed Metal Tonearm Overlay
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(width = armBoxW, height = armBoxH)
                                .semantics {
                                    contentDescription = "Mechanical tonearm. Drag left onto record to drop and scrub, or drag right to park and pause."
                                }
                                .testTag("vinyl_tonearm_drag_handle")
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = {
                                            isDraggingArm = true
                                            dragArmAngle = animatedArmAngle
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onTonearmLift()
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            // Dragging left swings arm inward across grooves; dragging right parks it
                                            dragArmAngle = (dragArmAngle - dragAmount.x * 0.24f)
                                                .coerceIn(ARM_PARK_DEG - 2f, ARM_INNER_GROOVE_DEG + 1.5f)
                                        },
                                        onDragEnd = {
                                            val landedOverRecord = dragArmAngle >= ARM_OUTER_GROOVE_DEG - 4f
                                            if (landedOverRecord) {
                                                val dropProg = ((dragArmAngle - ARM_OUTER_GROOVE_DEG) /
                                                    (ARM_INNER_GROOVE_DEG - ARM_OUTER_GROOVE_DEG)).coerceIn(0f, 1f)
                                                isArmParked = false
                                                isDraggingArm = false
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onTonearmDrop(dropProg, true)
                                            } else {
                                                isArmParked = true
                                                isDraggingArm = false
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onTonearmLift()
                                            }
                                        },
                                        onDragCancel = {
                                            isDraggingArm = false
                                        }
                                    )
                                }
                        ) {
                            // Cast shadow layer offset by armLift height
                            val shadowDx = 4.dp.value + armLift * 9f
                            val shadowDy = 6.dp.value + armLift * 12f
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        transformOrigin = TransformOrigin(0.72f, 0.16f)
                                        rotationZ = animatedArmAngle
                                        translationX = shadowDx * density
                                        translationY = shadowDy * density
                                        alpha = 0.44f - armLift * 0.16f
                                    }
                            ) {
                                val pivot = Offset(size.width * 0.72f, size.height * 0.16f)
                                val head = Offset(size.width * 0.46f, size.height * 0.85f)
                                val tubePath = Path().apply {
                                    moveTo(pivot.x, pivot.y)
                                    cubicTo(
                                        pivot.x + size.width * 0.08f, pivot.y + size.height * 0.28f,
                                        head.x - size.width * 0.08f, head.y - size.height * 0.28f,
                                        head.x, head.y
                                    )
                                }
                                drawPath(
                                    path = tubePath,
                                    color = Color.Black,
                                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }

                            // Metallic S-Shaped Tonearm Assembly
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        transformOrigin = TransformOrigin(0.72f, 0.16f)
                                        rotationZ = animatedArmAngle
                                        val liftScale = 1f + armLift * 0.045f
                                        scaleX = liftScale
                                        scaleY = liftScale
                                    }
                            ) {
                                val pivot = Offset(size.width * 0.72f, size.height * 0.16f)
                                val counterweightEnd = Offset(pivot.x + 8.dp.toPx(), pivot.y - 26.dp.toPx())
                                val head = Offset(size.width * 0.46f, size.height * 0.84f)
                                val tip = Offset(head.x - 10.dp.toPx(), head.y + 18.dp.toPx())

                                // Rear counterweight stub & brushed cylinder
                                drawLine(
                                    color = Color(0xFF9EA4B4),
                                    start = pivot,
                                    end = counterweightEnd,
                                    strokeWidth = 5.5.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = Color(0xFF3E424F),
                                    start = Offset(pivot.x + 3.dp.toPx(), pivot.y - 10.dp.toPx()),
                                    end = Offset(pivot.x + 7.dp.toPx(), pivot.y - 24.dp.toPx()),
                                    strokeWidth = 15.dp.toPx(),
                                    cap = StrokeCap.Butt
                                )
                                drawLine(
                                    color = Color(0xFFD5D9E4),
                                    start = Offset(pivot.x + 3.dp.toPx(), pivot.y - 12.dp.toPx()),
                                    end = Offset(pivot.x + 4.dp.toPx(), pivot.y - 14.dp.toPx()),
                                    strokeWidth = 16.dp.toPx()
                                )

                                // S-Shaped brushed aluminum arm tube
                                val sTube = Path().apply {
                                    moveTo(pivot.x, pivot.y)
                                    cubicTo(
                                        pivot.x + size.width * 0.08f, pivot.y + size.height * 0.28f,
                                        head.x - size.width * 0.08f, head.y - size.height * 0.28f,
                                        head.x, head.y
                                    )
                                }
                                drawPath(
                                    path = sTube,
                                    color = Color(0xFF676C7E),
                                    style = Stroke(width = 6.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                                drawPath(
                                    path = sTube,
                                    color = Color(0xFFE1E4EE),
                                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )

                                // Tonearm gimbal pivot base (layered metallic housing)
                                drawCircle(color = Color(0xFF1A1C24), radius = 21.dp.toPx(), center = pivot)
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        listOf(Color(0xFF474C5C), Color(0xFF222530)),
                                        center = Offset(pivot.x - 4.dp.toPx(), pivot.y - 4.dp.toPx()),
                                        radius = 20.dp.toPx()
                                    ),
                                    radius = 18.dp.toPx(),
                                    center = pivot
                                )
                                drawCircle(
                                    color = Color(0xFFD2D6E2),
                                    radius = 11.dp.toPx(),
                                    center = pivot,
                                    style = Stroke(width = 1.6.dp.toPx())
                                )
                                drawCircle(color = Color(0xFF111218), radius = 7.dp.toPx(), center = pivot)
                                drawCircle(color = strobeAccent.copy(alpha = 0.85f), radius = 2.6.dp.toPx(), center = pivot)

                                // Headshell collar & cartridge body
                                drawLine(
                                    color = Color(0xFFD4D8E4),
                                    start = Offset(head.x + 2.dp.toPx(), head.y - 2.dp.toPx()),
                                    end = Offset(head.x - 2.dp.toPx(), head.y + 4.dp.toPx()),
                                    strokeWidth = 7.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = Color(0xFF181920),
                                    start = head,
                                    end = tip,
                                    strokeWidth = 10.5.dp.toPx(),
                                    cap = StrokeCap.Butt
                                )
                                // Finger-lift lever on right side of headshell
                                drawLine(
                                    color = Color(0xFFCED2DF),
                                    start = Offset(head.x - 1.dp.toPx(), head.y + 4.dp.toPx()),
                                    end = Offset(head.x + 11.dp.toPx(), head.y + 9.dp.toPx()),
                                    strokeWidth = 2.2.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                                // Stylus needle tip indicator LED / diamond dot
                                drawCircle(
                                    color = if (armLift < 0.25f && state.isPlaying) strobeAccent else Color.White.copy(alpha = 0.65f),
                                    radius = 2.8.dp.toPx(),
                                    center = Offset(tip.x + 1.dp.toPx(), tip.y - 1.dp.toPx())
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    // Hardware Deck Apron: 33⅓ / 45 RPM Switch + Live Readout
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Tactile RPM hardware pill button (48.dp touch target!)
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF1F222C),
                            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    is45Rpm = !is45Rpm
                                    rpmClicks++
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onRpmChanged(if (is45Rpm) 1.35f else 1.0f)
                                }
                                .testTag("vinyl_rpm_toggle_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (is45Rpm) strobeAccent else Color(0xFF4ADE80))
                                )
                                Text(
                                    text = if (is45Rpm) "45" else "33⅓",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                    color = Color.White
                                )
                            }
                        }

                        // Live Deck Status Pill
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f).padding(start = 10.dp)
                        ) {
                            VfxWaveformVisualizer(
                                isPlaying = state.isPlaying && !isDraggingArm,
                                barCount = 8,
                                height = 14.dp,
                                barWidth = 2.dp,
                                color = if (isDraggingPlatter || isDraggingArm) strobeAccent else Color.White,
                                secondaryColor = Color.White.copy(alpha = 0.30f)
                            )
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp,
                                color = if (isDraggingPlatter || isDraggingArm) strobeAccent else Color.White.copy(alpha = 0.84f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

            if (showHint) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Drag wax to scratch • Lift arm to drop & scrub",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.50f),
                    letterSpacing = 0.4.sp
                )
            }
        }
    }
}

private fun wrapAngleDelta(deltaDeg: Float): Float {
    var d = deltaDeg % 360f
    if (d > 180f) d -= 360f
    if (d < -180f) d += 360f
    return d
}

private fun lerpColor(start: Color, end: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (end.red - start.red) * t,
        green = start.green + (end.green - start.green) * t,
        blue = start.blue + (end.blue - start.blue) * t,
        alpha = start.alpha + (end.alpha - start.alpha) * t
    )
}
