package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.media.PlaybackUiState
import com.example.model.AiMoodPlaylistResult
import com.example.model.CloudTrack
import com.example.model.UiState
import com.example.ui.components.AuraCard
import com.example.ui.components.TrackRow
import com.example.ui.theme.LocalAuraVisualConfig

@Composable
fun DiscoverScreen(
    playback: PlaybackUiState,
    selectedGenre: String,
    trendingState: UiState<List<CloudTrack>>,
    searchState: UiState<List<CloudTrack>>,
    aiMoodState: UiState<Pair<AiMoodPlaylistResult, List<CloudTrack>>>,
    onSelectGenre: (String) -> Unit,
    onSearch: (String) -> Unit,
    onGenerateAiMood: (String) -> Unit,
    onPlayTrack: (CloudTrack, List<CloudTrack>) -> Unit,
    onToggleFavorite: (CloudTrack) -> Unit
) {
    val cfg = LocalAuraVisualConfig.current
    val palette = cfg.palette
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var moodPrompt by rememberSaveable { mutableStateOf("") }
    val previewAiBanner = if (LocalInspectionMode.current) painterResource(R.drawable.img_ai_dj_banner) else null

    val genres = listOf("All", "Electronic", "Hip-Hop/Rap", "Lo-Fi", "Pop", "Ambient", "House", "R&B/Soul", "Rock")
    val quickMoods = listOf("Late night drive", "Gym PR energy", "Rainy study lo-fi", "Sunset rooftop")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Discover & AI DJ", style = MaterialTheme.typography.headlineMedium, color = palette.onBackground)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search tracks, artists, vibes…") },
                leadingIcon = { Icon(Icons.Rounded.Search, "Search", tint = palette.primary) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = ""; onSearch("") }) {
                            Icon(Icons.Rounded.Close, "Clear search")
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch(searchQuery) }),
                shape = RoundedCornerShape(cfg.cornerRadiusDp.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.primary,
                    unfocusedBorderColor = palette.borderColor.copy(alpha = 0.5f),
                    focusedContainerColor = palette.surface,
                    unfocusedContainerColor = palette.surface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("discover_search_input")
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                genres.forEach { genre ->
                    FilterChip(
                        selected = selectedGenre == genre,
                        onClick = { onSelectGenre(genre) },
                        label = { Text(genre, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.primary,
                            selectedLabelColor = palette.onPrimary
                        )
                    )
                }
            }
        }

        // AI Mood DJ Panel
        item {
            AuraCard(shimmerBorder = true, sheenSweep = true) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(108.dp)
                            .clip(RoundedCornerShape(topStart = cfg.cornerRadiusDp.dp, topEnd = cfg.cornerRadiusDp.dp))
                    ) {
                        AsyncImage(
                            model = R.drawable.img_ai_dj_banner,
                            contentDescription = "AI Mood DJ visualizer banner",
                            placeholder = previewAiBanner,
                            error = previewAiBanner,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Black.copy(alpha = 0.25f), palette.surface.copy(alpha = 0.92f))
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, "AI DJ", tint = palette.secondary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Gemini AI Mood DJ", style = MaterialTheme.typography.titleLarge, color = palette.onSurface)
                        }
                    }

                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = moodPrompt,
                            onValueChange = { moodPrompt = it },
                            placeholder = { Text("Describe your vibe… e.g. neon rooftop synth") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_mood_prompt_input")
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            quickMoods.forEach { mood ->
                                FilterChip(
                                    selected = false,
                                    onClick = { moodPrompt = mood },
                                    label = { Text(mood, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        Button(
                            onClick = { onGenerateAiMood(moodPrompt) },
                            enabled = moodPrompt.isNotBlank() && aiMoodState !is UiState.Loading,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("generate_ai_playlist_button")
                        ) {
                            if (aiMoodState is UiState.Loading) {
                                CircularProgressIndicator(Modifier.size(18.dp), color = palette.onPrimary, strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Curating tracks…")
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, "Curate", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Build Smart Cloud Playlist")
                            }
                        }
                    }
                }
            }
        }

        // AI Mood Result
        when (aiMoodState) {
            is UiState.Success -> {
                val (meta, tracks) = aiMoodState.data
                item {
                    AuraCard(containerColor = palette.surfaceVariant, accentBorder = true) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(meta.moodTag.uppercase(), style = MaterialTheme.typography.labelSmall, color = palette.secondary)
                            Text(meta.playlistName, style = MaterialTheme.typography.titleLarge, color = palette.onSurface)
                            Text(meta.vibeSummary, style = MaterialTheme.typography.bodyMedium, color = palette.mutedText)
                        }
                    }
                }
                items(tracks, key = { "ai_${it.externalId}" }) { track ->
                    TrackRow(
                        track = track,
                        isCurrent = playback.currentTrack?.streamOrUri == track.streamOrUri,
                        isPlaying = playback.isPlaying,
                        onPlay = { onPlayTrack(track, tracks) },
                        onToggleFavorite = { onToggleFavorite(track) }
                    )
                }
            }
            is UiState.Error -> {
                item {
                    AuraCard(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)) {
                        Text(
                            text = aiMoodState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
            else -> Unit
        }

        // Active Search or Genre Results
        val activeListState = if (searchQuery.isNotBlank() && searchState !is UiState.Idle) searchState else trendingState
        item {
            Text(
                text = if (searchQuery.isNotBlank() && searchState !is UiState.Idle) "Search Results" else "$selectedGenre Trending",
                style = MaterialTheme.typography.titleLarge,
                color = palette.onBackground
            )
        }
        when (activeListState) {
            is UiState.Loading -> {
                item {
                    Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = palette.primary)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    AuraCard {
                        Text(activeListState.message, modifier = Modifier.padding(16.dp), color = palette.onSurface)
                    }
                }
            }
            is UiState.Success -> {
                if (activeListState.data.isEmpty()) {
                    item {
                        Text("No tracks matched. Try another keyword.", color = palette.mutedText)
                    }
                } else {
                    items(activeListState.data, key = { "disc_${it.externalId.ifBlank { it.streamOrUri }}" }) { track ->
                        TrackRow(
                            track = track,
                            isCurrent = playback.currentTrack?.streamOrUri == track.streamOrUri,
                            isPlaying = playback.isPlaying,
                            onPlay = { onPlayTrack(track, activeListState.data) },
                            onToggleFavorite = { onToggleFavorite(track) }
                        )
                    }
                }
            }
            UiState.Idle -> Unit
        }
    }
}
