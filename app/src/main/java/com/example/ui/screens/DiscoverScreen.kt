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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.data.IndianTasteEngine
import com.example.media.PlaybackUiState
import com.example.model.AiMoodPlaylistResult
import com.example.model.CloudTrack
import com.example.model.UiState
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
    onToggleFavorite: (CloudTrack) -> Unit,
    favoriteKeys: Set<String> = emptySet(),
    onAddToPlaylist: ((CloudTrack) -> Unit)? = null
) {
    val palette = LocalAuraVisualConfig.current.palette
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var moodPrompt by rememberSaveable { mutableStateOf("") }
    var showAiDj by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(searchQuery) {
        if (searchQuery.isBlank()) return@LaunchedEffect
        if (searchQuery.trim().length < 2) return@LaunchedEffect
        delay(350L)
        onSearch(searchQuery.trim())
    }

    val genres = IndianTasteEngine.HOME_MOOD_PILLS
    val quickMoods = listOf(
        "Karan Aujla vibe",
        "Dhanda Nyoliwala",
        "Sidhu Moose Wala",
        "Seedhe Maut DHH",
        "Hindi Lo-Fi rain",
        "Bollywood night"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Search",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.onBackground
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (showAiDj) palette.primary else palette.surfaceVariant,
                        border = BorderStroke(0.6.dp, palette.borderColor),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { showAiDj = !showAiDj }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = "AI DJ",
                                tint = if (showAiDj) palette.onPrimary else palette.onSurface,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "AI Mix",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (showAiDj) palette.onPrimary else palette.onSurface
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Songs, artists, or moods", color = palette.mutedText) },
                    leadingIcon = { Icon(Icons.Rounded.Search, "Search", tint = palette.mutedText) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = ""; onSearch("") }) {
                                Icon(Icons.Rounded.Close, "Clear search", tint = palette.mutedText)
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch(searchQuery) }),
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.primary.copy(alpha = 0.4f),
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = palette.surfaceVariant,
                        unfocusedContainerColor = palette.surface.copy(alpha = 0.88f),
                        focusedTextColor = palette.onBackground,
                        unfocusedTextColor = palette.onBackground
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("discover_search_input")
                )
            }
        }

        // Minimal genre pills
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                genres.forEach { genre ->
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
                            modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp)
                        )
                    }
                }
            }
        }

        // Clean collapsible AI Mix card (zero loud banner)
        if (showAiDj || aiMoodState !is UiState.Idle) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.surface,
                    border = BorderStroke(0.8.dp, palette.borderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "AI Mood Mix",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onSurface
                        )
                        OutlinedTextField(
                            value = moodPrompt,
                            onValueChange = { moodPrompt = it },
                            placeholder = { Text("Describe a vibe…", color = palette.mutedText) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.primary.copy(alpha = 0.5f),
                                unfocusedBorderColor = palette.borderColor
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_mood_prompt_input")
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            quickMoods.forEach { mood ->
                                Surface(
                                    shape = CircleShape,
                                    color = palette.surfaceVariant,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { moodPrompt = mood }
                                ) {
                                    Text(
                                        text = mood,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.onSurface,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                        Button(
                            onClick = { onGenerateAiMood(moodPrompt) },
                            enabled = moodPrompt.isNotBlank() && aiMoodState !is UiState.Loading,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("generate_ai_playlist_button")
                        ) {
                            if (aiMoodState is UiState.Loading) {
                                CircularProgressIndicator(
                                    Modifier.size(16.dp),
                                    color = palette.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Building mix…")
                            } else {
                                Text("Generate Mix", fontWeight = FontWeight.SemiBold)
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
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text(
                            text = meta.playlistName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.onBackground
                        )
                        Text(
                            text = meta.vibeSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.mutedText
                        )
                    }
                }
                items(tracks, key = { "ai_${it.externalId}" }) { track ->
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
            is UiState.Error -> {
                item {
                    Text(
                        text = aiMoodState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
            else -> Unit
        }

        val activeListState = if (searchQuery.isNotBlank() && searchState !is UiState.Idle) searchState else trendingState
        item {
            Text(
                text = when {
                    searchQuery.isNotBlank() && searchState !is UiState.Idle -> "Results"
                    selectedGenre == "For You" -> "For you • Indian picks"
                    else -> "$selectedGenre charts"
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = palette.onBackground,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        when (activeListState) {
            is UiState.Loading -> {
                item {
                    Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            color = palette.primary,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(
                        text = activeListState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedText,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
            is UiState.Success -> {
                if (activeListState.data.isEmpty()) {
                    item {
                        Text(
                            text = "No matching tracks found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.mutedText,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                } else {
                    items(activeListState.data, key = { "disc_${it.externalId.ifBlank { it.streamOrUri }}" }) { track ->
                        val liked = track.favorite || track.streamOrUri in favoriteKeys || (track.externalId.isNotBlank() && track.externalId in favoriteKeys)
                        TrackRow(
                            track = track,
                            isCurrent = playback.currentTrack?.streamOrUri == track.streamOrUri,
                            isPlaying = playback.isPlaying,
                            onPlay = { onPlayTrack(track, activeListState.data) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            isFavoriteOverride = liked,
                            onAddToPlaylist = onAddToPlaylist?.let { cb -> { cb(track) } },
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            }
            UiState.Idle -> Unit
        }
    }
}
