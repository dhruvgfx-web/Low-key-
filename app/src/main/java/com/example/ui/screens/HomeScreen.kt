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
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.IndianTasteEngine
import com.example.data.TasteSnapshot
import com.example.media.PlaybackUiState
import com.example.model.CloudTrack
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackRow
import com.example.ui.theme.LocalAuraVisualConfig

/**
 * Clean Mochy-style Home feed: music FIRST, zero loud marketing banners or clutter.
 * Wordmark + quick icons → Mood filter chips → Quick Picks 2-col grid →
 * Trending horizontal art shelf → Top Songs vertical list → Recently Played.
 */
@Composable
fun HomeScreen(
    profile: UserProfile,
    playback: PlaybackUiState,
    selectedGenre: String,
    trendingState: UiState<List<CloudTrack>>,
    cloudTracks: List<CloudTrack>,
    isGuest: Boolean,
    onSelectGenre: (String) -> Unit,
    onPlayTrack: (CloudTrack, List<CloudTrack>) -> Unit,
    onToggleFavorite: (CloudTrack) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenAudioLab: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetryTrending: () -> Unit,
    onSignIn: () -> Unit,
    favoriteKeys: Set<String> = emptySet(),
    onAddToPlaylist: ((CloudTrack) -> Unit)? = null,
    tasteSnapshot: TasteSnapshot = TasteSnapshot(),
    moreLikeTracks: UiState<List<CloudTrack>> = UiState.Idle,
    onStartSmartRadio: (String?) -> Unit = {}
) {
    val palette = LocalAuraVisualConfig.current.palette
    val moods = IndianTasteEngine.HOME_MOOD_PILLS

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Minimal Mochy Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "lowkey",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.onBackground,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onOpenAudioLab, modifier = Modifier.testTag("home_eq_button")) {
                    Icon(
                        imageVector = Icons.Rounded.Equalizer,
                        contentDescription = "Audio EQ",
                        tint = palette.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(onClick = onOpenSearch, modifier = Modifier.testTag("home_search_button")) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search music",
                        tint = palette.onBackground,
                        modifier = Modifier.size(23.dp)
                    )
                }
                IconButton(
                    onClick = if (isGuest) onSignIn else onOpenSettings,
                    modifier = Modifier.testTag("home_profile_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountCircle,
                        contentDescription = if (isGuest) "Sign in" else profile.displayName,
                        tint = if (isGuest) palette.mutedText else palette.onBackground,
                        modifier = Modifier.size(25.dp)
                    )
                }
            }
        }

        // Minimal Mood / Genre Pills
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                moods.forEach { genre ->
                    val selected = selectedGenre == genre
                    val label = if (genre == "Hip-Hop/Rap") "Hip-Hop" else if (genre == "R&B/Soul") "R&B" else genre
                    Surface(
                        shape = CircleShape,
                        color = if (selected) palette.primary else palette.surfaceVariant.copy(alpha = 0.72f),
                        border = null,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onSelectGenre(genre) }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) palette.onPrimary else palette.onSurface,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                        )
                    }
                }
            }
        }


        when (trendingState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = palette.primary,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Couldn't load music right now",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.onBackground
                        )
                        Text(
                            text = trendingState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.mutedText
                        )
                        Button(
                            onClick = onRetryTrending,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary
                            )
                        ) {
                            Icon(Icons.Rounded.Refresh, "Retry", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry")
                        }
                    }
                }
            }
            is UiState.Success -> {
                val tracks = trendingState.data

                // Quick Picks 2-column compact dark grid (exact Mochy / YTM feel)
                if (tracks.size >= 4) {
                    item {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Quick picks",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.onBackground
                            )
                            tracks.take(6).chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    pair.forEach { track ->
                                        val isCur = playback.currentTrack?.streamOrUri == track.streamOrUri
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { onPlayTrack(track, tracks) },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isCur) palette.surfaceVariant else palette.surface.copy(alpha = 0.82f),
                                            border = if (isCur) BorderStroke(0.8.dp, palette.primary.copy(alpha = 0.42f)) else null
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(end = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                TrackArtwork(
                                                    artworkUrl = track.artworkUrl,
                                                    contentDescription = track.title,
                                                    size = 48.dp,
                                                    cornerRadiusDp = 9
                                                )
                                                Spacer(Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = track.title,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.SemiBold,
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
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                // Clean Square Album Art Shelf (borderless editorial carousel)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when (selectedGenre) {
                                    "For You" -> "For you"
                                    "All" -> "Trending now"
                                    else -> "$selectedGenre picks"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.onBackground
                            )
                            IconButton(onClick = onRetryTrending) {
                                Icon(
                                    Icons.Rounded.Refresh,
                                    "Refresh",
                                    tint = palette.mutedText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(tracks.take(12), key = { "shelf_${it.externalId.ifBlank { it.streamOrUri }}" }) { track ->
                                val isCur = playback.currentTrack?.streamOrUri == track.streamOrUri
                                Column(
                                    modifier = Modifier
                                        .width(137.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onPlayTrack(track, tracks) }
                                ) {
                                    TrackArtwork(
                                        artworkUrl = track.artworkUrl,
                                        contentDescription = track.title,
                                        size = 137.dp,
                                        cornerRadiusDp = 14
                                    )
                                    Spacer(Modifier.height(7.dp))
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isCur) palette.primary else palette.onBackground,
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

                // Mochy-style circular artist picks (tap to start artist radio — zero clutter!)
                if (tasteSnapshot.topArtists.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Artists for you",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.onBackground,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(tasteSnapshot.topArtists.take(6), key = { "artist_$it" }) { artist ->
                                    val initials = artist.split(" ")
                                        .filter { it.isNotBlank() }
                                        .take(2)
                                        .joinToString("") { it.first().uppercase() }
                                        .ifBlank { "A" }
                                    Column(
                                        modifier = Modifier
                                            .width(88.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { onStartSmartRadio(artist) }
                                            .padding(vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(76.dp)
                                                .clip(CircleShape)
                                                .background(palette.surfaceVariant),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = initials,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.onSurface
                                            )
                                        }
                                        Text(
                                            text = artist,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = palette.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Adaptive "More like <Top Artist>" shelf
                if (moreLikeTracks is UiState.Success && moreLikeTracks.data.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "More like ${tasteSnapshot.topArtistAnchor}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.onBackground,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(
                                    moreLikeTracks.data,
                                    key = { "more_${it.externalId.ifBlank { it.streamOrUri }}" }
                                ) { track ->
                                    val isCur = playback.currentTrack?.streamOrUri == track.streamOrUri
                                    Column(
                                        modifier = Modifier
                                            .width(137.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { onPlayTrack(track, moreLikeTracks.data) }
                                    ) {
                                        TrackArtwork(
                                            artworkUrl = track.artworkUrl,
                                            contentDescription = track.title,
                                            size = 137.dp,
                                            cornerRadiusDp = 14
                                        )
                                        Spacer(Modifier.height(7.dp))
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isCur) palette.primary else palette.onBackground,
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

                // Clean Editorial Track List
                item {
                    Text(
                        text = "Top songs",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.onBackground,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                items(tracks.drop(6).take(10).ifEmpty { tracks.take(8) }, key = { "top_${it.externalId.ifBlank { it.streamOrUri }}" }) { track ->
                    val liked = track.favorite || track.streamOrUri in favoriteKeys || (track.externalId.isNotBlank() && track.externalId in favoriteKeys)
                    TrackRow(
                        track = track,
                        isCurrent = playback.currentTrack?.streamOrUri == track.streamOrUri,
                        isPlaying = playback.isPlaying,
                        onPlay = { onPlayTrack(track, tracks) },
                        onToggleFavorite = { onToggleFavorite(track) },
                        isFavoriteOverride = liked,
                        onAddToPlaylist = onAddToPlaylist?.let { cb -> { cb(track) } },
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }
            UiState.Idle -> Unit
        }

        // Recently Played / Saved
        if (cloudTracks.isNotEmpty()) {
            item {
                Text(
                    text = "Recently played",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            items(cloudTracks.take(8), key = { "rec_${it.id.ifBlank { it.streamOrUri }}" }) { track ->
                val liked = track.favorite || track.streamOrUri in favoriteKeys || (track.externalId.isNotBlank() && track.externalId in favoriteKeys)
                TrackRow(
                    track = track,
                    isCurrent = playback.currentTrack?.streamOrUri == track.streamOrUri,
                    isPlaying = playback.isPlaying,
                    onPlay = { onPlayTrack(track, cloudTracks) },
                    onToggleFavorite = { onToggleFavorite(track) },
                    isFavoriteOverride = liked,
                    onAddToPlaylist = onAddToPlaylist?.let { cb -> { cb(track) } },
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }
}
