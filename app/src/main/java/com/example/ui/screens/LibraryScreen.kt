package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.media.PlaybackUiState
import com.example.model.CloudPlaylist
import com.example.model.CloudTrack
import com.example.ui.components.AuraCard
import com.example.ui.components.TrackRow
import com.example.ui.theme.LocalAuraVisualConfig

@Composable
fun LibraryScreen(
    playback: PlaybackUiState,
    cloudTracks: List<CloudTrack>,
    playlists: List<CloudPlaylist>,
    isScanningFolder: Boolean,
    isGuest: Boolean,
    onConnectFolderUri: (android.net.Uri) -> Unit,
    onPickAudioFiles: (List<android.net.Uri>) -> Unit,
    onScanMediaStore: () -> Unit,
    onPlayTrack: (CloudTrack, List<CloudTrack>) -> Unit,
    onToggleFavorite: (CloudTrack) -> Unit,
    onCreatePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit
) {
    val palette = LocalAuraVisualConfig.current.palette
    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var newPlName by remember { mutableStateOf("") }
    var newPlDesc by remember { mutableStateOf("") }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri -> if (uri != null) onConnectFolderUri(uri) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> if (uris.isNotEmpty()) onPickAudioFiles(uris) }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onScanMediaStore()
    }

    val favorites = remember(cloudTracks) { cloudTracks.filter { it.favorite } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color.Transparent),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(if (isGuest) "Your Library (Local)" else "Cloud Library", style = MaterialTheme.typography.headlineMedium, color = palette.onBackground)
                IconButton(
                    onClick = { showCreatePlaylist = true },
                    modifier = Modifier.testTag("create_playlist_button")
                ) {
                    Icon(Icons.Rounded.Add, "Create playlist", tint = palette.primary)
                }
            }
        }

        // Phone Music Folder -> Cloud Sync Hub
        item {
            AuraCard(shimmerBorder = true) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CloudUpload, "Folder sync", tint = palette.secondary, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isGuest) "Phone Music Folder (Local)" else "Phone Folder → Cloud Account", style = MaterialTheme.typography.titleLarge, color = palette.onSurface)
                    }
                    Text(
                        text = if (isGuest) {
                            "Connect any phone songs folder or audio files to play locally right away. Sign in with Google anytime to sync your playlists to the cloud."
                        } else {
                            "Connect any phone songs folder or audio files. Tracks play locally instantly and their full metadata, tags, and playlists sync to your signed-in Google account via Firestore."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedText
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { folderPicker.launch(null) },
                            enabled = !isScanningFolder,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("connect_folder_button")
                        ) {
                            if (isScanningFolder) {
                                CircularProgressIndicator(Modifier.size(16.dp), color = palette.onPrimary, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.CreateNewFolder, "Folder", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Folder", maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = { filePicker.launch(arrayOf("audio/*")) },
                            enabled = !isScanningFolder,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.AudioFile, "Pick files", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Files", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { permissionLauncher.launch(audioPermission) },
                            enabled = !isScanningFolder,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.PhoneAndroid, "Scan device", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Scan", maxLines = 1)
                        }
                    }
                    Text(
                        text = "Note: Raw MP3/FLAC binary blob backup requires enabling Firebase Storage in your Firebase Console; catalog & playlist sync is active right now.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedText.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // Tabs
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All (${cloudTracks.size})", "Favorites (${favorites.size})", "Playlists (${playlists.size})").forEachIndexed { idx, label ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.primary,
                            selectedLabelColor = palette.onPrimary
                        )
                    )
                }
            }
        }

        when (selectedTab) {
            0 -> {
                if (cloudTracks.isEmpty()) {
                    item { EmptyLibraryCard("Connect a music folder above or play a track on Discover to build your cloud catalog.") }
                } else {
                    items(cloudTracks, key = { it.id.ifBlank { it.streamOrUri } }) { track ->
                        TrackRow(
                            track = track,
                            isCurrent = playback.currentTrack?.streamOrUri == track.streamOrUri,
                            isPlaying = playback.isPlaying,
                            onPlay = { onPlayTrack(track, cloudTracks) },
                            onToggleFavorite = { onToggleFavorite(track) }
                        )
                    }
                }
            }
            1 -> {
                if (favorites.isEmpty()) {
                    item { EmptyLibraryCard("Tap the heart icon on any track to save it to your Cloud Favorites.") }
                } else {
                    items(favorites, key = { "fav_${it.id}" }) { track ->
                        TrackRow(
                            track = track,
                            isCurrent = playback.currentTrack?.streamOrUri == track.streamOrUri,
                            isPlaying = playback.isPlaying,
                            onPlay = { onPlayTrack(track, favorites) },
                            onToggleFavorite = { onToggleFavorite(track) }
                        )
                    }
                }
            }
            2 -> {
                if (playlists.isEmpty()) {
                    item { EmptyLibraryCard("Create a playlist, import from Spotify, scan a phone folder, or ask the AI Mood DJ.") }
                } else {
                    items(playlists, key = { it.id }) { pl ->
                        val plTracks = pl.trackIds.mapNotNull { id -> cloudTracks.firstOrNull { it.id == id } }
                        AuraCard(
                            onClick = {
                                plTracks.firstOrNull()?.let { onPlayTrack(it, plTracks) }
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.LibraryMusic, "Playlist", tint = palette.primary, modifier = Modifier.size(30.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pl.name, style = MaterialTheme.typography.titleMedium, color = palette.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${pl.source} • ${pl.trackIds.size} tracks${if (pl.moodTag.isNotBlank()) " • ${pl.moodTag}" else ""}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.mutedText,
                                        maxLines = 1
                                    )
                                }
                                IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                    Icon(Icons.Rounded.Delete, "Delete playlist", tint = palette.mutedText)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylist) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false },
            title = { Text("New Cloud Playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newPlName,
                        onValueChange = { newPlName = it },
                        label = { Text("Playlist name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newPlDesc,
                        onValueChange = { newPlDesc = it },
                        label = { Text("Description (optional)") }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPlName.isNotBlank()) {
                            onCreatePlaylist(newPlName, newPlDesc)
                            newPlName = ""
                            newPlDesc = ""
                            showCreatePlaylist = false
                        }
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylist = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun EmptyLibraryCard(tip: String) {
    val palette = LocalAuraVisualConfig.current.palette
    AuraCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Rounded.LibraryMusic, "Empty", tint = palette.primary.copy(alpha = 0.6f), modifier = Modifier.size(36.dp))
            Spacer(Modifier.height(8.dp))
            Text(tip, style = MaterialTheme.typography.bodyMedium, color = palette.mutedText)
        }
    }
}
