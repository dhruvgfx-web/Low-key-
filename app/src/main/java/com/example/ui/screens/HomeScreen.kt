package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.media.PlaybackUiState
import com.example.model.AuraTemplateId
import com.example.model.CloudTrack
import com.example.model.UiState
import com.example.model.UserProfile
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import com.example.ui.components.AuraCard
import com.example.ui.components.AuraMotionCard
import com.example.ui.components.StaggeredVfxEntry
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackRow
import com.example.ui.components.VfxWaveformVisualizer
import com.example.ui.theme.AuraPalettes
import com.example.ui.theme.LocalAuraVisualConfig

@Composable
fun HomeScreen(
    profile: UserProfile,
    playback: PlaybackUiState,
    trendingState: UiState<List<CloudTrack>>,
    cloudTracks: List<CloudTrack>,
    isGuest: Boolean,
    onSelectTemplate: (AuraTemplateId) -> Unit,
    onPlayTrack: (CloudTrack, List<CloudTrack>) -> Unit,
    onToggleFavorite: (CloudTrack) -> Unit,
    onOpenDiscoverAi: () -> Unit,
    onQuickGenre: (String) -> Unit,
    onOpenStudioTemplates: () -> Unit,
    onRetryTrending: () -> Unit,
    onUpgradeFromGuest: () -> Unit
) {
    val cfg = LocalAuraVisualConfig.current
    val palette = cfg.palette
    val previewBanner = if (LocalInspectionMode.current) painterResource(R.drawable.img_hero_studio) else null
    val inf = rememberInfiniteTransition(label = "home_hero_motion")
    val heroScale by inf.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(8500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "home_hero_scale"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header + Streak badge
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "WELCOME BACK",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary
                    )
                    Text(
                        text = profile.displayName.ifBlank { "Lowkey Listener" },
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = palette.surfaceVariant,
                    border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = "Daily streak",
                            tint = palette.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${profile.dailyStreak}d",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.onSurface
                        )
                    }
                }
                IconButton(onClick = onOpenStudioTemplates) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = "Open template studio",
                        tint = palette.primary
                    )
                }
            }
        }

        // Guest Mode Upgrade Pill
        if (isGuest) {
            item {
                StaggeredVfxEntry(index = 0) {
                    AuraMotionCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("home_guest_upgrade_banner"),
                        containerColor = palette.surfaceVariant,
                        shimmerBorder = true,
                        onClick = onUpgradeFromGuest
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("GUEST MODE • FREE & LOCAL", style = MaterialTheme.typography.labelSmall, color = palette.secondary)
                                Text("Tap to sign in with Google & sync cloud", style = MaterialTheme.typography.bodyMedium, color = palette.onSurface)
                            }
                            Surface(shape = CircleShape, color = palette.primary) {
                                Text(
                                    "Sync",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.onPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Hero Studio Banner with Ken Burns drift & Live Waveform
        item {
            StaggeredVfxEntry(index = 1) {
                AuraMotionCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(198.dp),
                    shimmerBorder = true,
                    sheenSweep = true,
                    enableTilt = true,
                    onClick = onOpenDiscoverAi
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = R.drawable.img_hero_studio,
                            contentDescription = "Lowkey Studio hero visual",
                            placeholder = previewBanner,
                            error = previewBanner,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = heroScale
                                    scaleY = heroScale
                                }
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0.80f),
                                            Color.Black.copy(alpha = 0.22f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        shape = CircleShape,
                                        color = palette.primary.copy(alpha = 0.92f)
                                    ) {
                                        Text(
                                            text = "SKIN: ${cfg.templateId.displayName.uppercase()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.onPrimary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.55f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Rounded.CloudDone, "Status", tint = Color.White, modifier = Modifier.size(12.dp))
                                            Text(
                                                if (isGuest) "LOCAL LIVE" else "CLOUD LIVE",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                                VfxWaveformVisualizer(
                                    isPlaying = playback.isPlaying,
                                    barCount = 7,
                                    height = 18.dp,
                                    barWidth = 2.5.dp,
                                    color = palette.primary,
                                    secondaryColor = palette.secondary
                                )
                            }

                            Column {
                                Text(
                                    text = "Drop a mood. Let AI spin the room.",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White
                                )
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = onOpenDiscoverAi,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.primary,
                                        contentColor = palette.onPrimary
                                    ),
                                    modifier = Modifier.testTag("home_open_ai_dj_button")
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, "AI DJ", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Launch AI Mood DJ", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }

        // High-Retention Quick Vibe Jump Strip
        item {
            StaggeredVfxEntry(index = 2) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "Electronic" to "Neon Synth",
                        "Lo-Fi" to "Study Lo-Fi",
                        "Hip-Hop/Rap" to "Late Night Trap",
                        "Ambient" to "Deep Focus",
                        "House" to "Rooftop House",
                        "R&B/Soul" to "Velvet R&B"
                    ).forEach { (genre, label) ->
                        AuraMotionCard(
                            containerColor = palette.surfaceVariant,
                            enableTilt = true,
                            onClick = { onQuickGenre(genre) }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }

        // Instant 8-Template Switcher Rail
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Instant Vibe Templates (8)",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.onBackground
                    )
                    Text(
                        text = "Customize",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenStudioTemplates)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AuraTemplateId.entries.forEach { id ->
                        val p = AuraPalettes.getValue(id)
                        val selected = id == cfg.templateId
                        AuraMotionCard(
                            modifier = Modifier
                                .width(118.dp)
                                .testTag("quick_template_${id.name.lowercase()}"),
                            containerColor = p.surface,
                            shimmerBorder = selected,
                            enableTilt = true,
                            onClick = { onSelectTemplate(id) }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(Modifier.size(14.dp).clip(CircleShape).background(p.primary))
                                    Box(Modifier.size(14.dp).clip(CircleShape).background(p.secondary))
                                    Box(Modifier.size(14.dp).clip(CircleShape).background(p.tertiary))
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = id.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = p.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (selected) "ACTIVE" else if (p.isDark) "DARK" else "LIGHT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = p.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Mochy-Style Quick Picks 2-Column Compact Grid
        if (trendingState is UiState.Success && trendingState.data.size >= 4) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Quick Picks",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.onBackground
                    )
                    trendingState.data.take(6).chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { track ->
                                val isCur = playback.currentTrack?.streamOrUri == track.streamOrUri
                                AuraMotionCard(
                                    modifier = Modifier.weight(1f),
                                    containerColor = palette.surfaceVariant,
                                    shimmerBorder = isCur && playback.isPlaying,
                                    accentBorder = isCur,
                                    enableTilt = true,
                                    onClick = { onPlayTrack(track, trendingState.data) }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TrackArtwork(
                                            artworkUrl = track.artworkUrl,
                                            contentDescription = track.title,
                                            size = 44.dp,
                                            cornerRadiusDp = 10
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = track.title,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (isCur) palette.primary else palette.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = track.artist,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.mutedText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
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

        // Trending on Audius Horizontal Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Trending Now",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.onBackground
                        )
                        Text(
                            text = "Full-length streams via Audius API",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.mutedText
                        )
                    }
                    IconButton(onClick = onRetryTrending) {
                        Icon(Icons.Rounded.Refresh, "Refresh trending", tint = palette.primary)
                    }
                }

                when (trendingState) {
                    is UiState.Loading -> {
                        Box(Modifier.fillMaxWidth().height(170.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = palette.primary)
                        }
                    }
                    is UiState.Error -> {
                        AuraCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(trendingState.message, style = MaterialTheme.typography.bodyMedium, color = palette.onSurface)
                                Spacer(Modifier.height(8.dp))
                                Button(onClick = onRetryTrending) {
                                    Text("Retry stream")
                                }
                            }
                        }
                    }
                    is UiState.Success -> {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(trendingState.data.take(12)) { track ->
                                val isCur = playback.currentTrack?.streamOrUri == track.streamOrUri
                                AuraCard(
                                    modifier = Modifier.width(158.dp),
                                    accentBorder = isCur,
                                    shimmerBorder = isCur && playback.isPlaying,
                                    sheenSweep = isCur,
                                    onClick = { onPlayTrack(track, trendingState.data) }
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Box {
                                            TrackArtwork(
                                                artworkUrl = track.artworkUrl,
                                                contentDescription = track.title,
                                                size = 138.dp
                                            )
                                            Surface(
                                                shape = CircleShape,
                                                color = palette.primary,
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(6.dp)
                                                    .size(34.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(Icons.Rounded.PlayArrow, "Play", tint = palette.onPrimary, modifier = Modifier.size(20.dp))
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (isCur) palette.primary else palette.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = track.artist,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.mutedText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                    UiState.Idle -> Unit
                }
            }
        }

        // Synced / Local Recent Tracks section
        if (cloudTracks.isNotEmpty()) {
            item {
                Text(
                    text = if (isGuest) "Recently Played (Local)" else "Synced to Your Account",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            items(cloudTracks.take(10), key = { it.id.ifBlank { it.streamOrUri } }) { track ->
                TrackRow(
                    track = track,
                    isCurrent = playback.currentTrack?.streamOrUri == track.streamOrUri,
                    isPlaying = playback.isPlaying,
                    onPlay = { onPlayTrack(track, cloudTracks) },
                    onToggleFavorite = { onToggleFavorite(track) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}
