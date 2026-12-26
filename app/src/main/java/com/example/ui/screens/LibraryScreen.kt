package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.media.PlaybackUiState
import com.example.model.CloudPlaylist
import com.example.model.CloudTrack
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
    onDeletePlaylist: (String) -> Unit,
    onAddToPlaylist: ((CloudTrack) -> Unit)? = null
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
            .background(Color.Transparent),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Library",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.onBackground
                    )
                    Text(
                        text = if (isGuest) "Local device storage" else "Synced to cloud",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedText
                    )
                }
                IconButton(
                    onClick = { showCreatePlaylist = true },
                    modifier = Modifier.testTag("create_playlist_button")
                ) {
                    Icon(Icons.Rounded.Add, "Create playlist", tint = palette.onBackground, modifier = Modifier.size(26.dp))
                }
            }
        }

        // Clean compact Local Import Strip (Mochy minimal row)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ImportChip(
                    icon = Icons.Rounded.CreateNewFolder,
                    label = if (isScanningFolder) "Scanning…" else "Folder",
                    enabled = !isScanningFolder,
                    modifier = Modifier.weight(1f).testTag("connect_folder_button"),
                    onClick = { folderPicker.launch(null) }
                )
                ImportChip(
                    icon = Icons.Rounded.AudioFile,
                    label = "Files",
                    enabled = !isScanningFolder,
                    modifier = Modifier.weight(1f),
                    onClick = { filePicker.launch(arrayOf("audio/*")) }
                )
                ImportChip(
                    icon = Icons.Rounded.PhoneAndroid,
                    label = "Scan",
                    enabled = !isScanningFolder,
                    modifier = Modifier.weight(1f),
                    onClick = { permissionLauncher.launch(audioPermission) }
                )
            }
        }

        // Minimal segment pills
        item {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Songs (${cloudTracks.size})",
                    "Likes (${favorites.size})",
                    "Playlists (${playlists.size})"
                ).forEachIndexed { idx, label ->
                    val selected = selectedTab == idx
                    Surface(
                        shape = CircleShape,
                        color = if (selected) palette.primary else palette.surfaceVariant.copy(alpha = 0.72f),
                        border = null,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { selectedTab = idx }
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

        when (selectedTab) {
            0 -> {
                if (cloudTracks.isEmpty()) {
                    item { EmptyLibraryNote("Play a track on Home or import local audio files above.") }
                } else {
                    item {
                        LibraryPlayShuffleRow(
                            onPlayAll = { onPlayTrack(cloudTracks.first(), cloudTracks) },
                            onShuffle = {
                                val shuffled = cloudTracks.shuffled()
                                onPlayTrack(shuffled.first(), shuffled)
                            }
                        )
                    }
                    items(cloudTracks, key = { it.id.ifBlank { it.streamOrUri } }) { track ->
                        TrackRow(
                            track = track,
                            isCurrent = playback.currentTrack?.streamOrUri == track.streamOrUri,
                            isPlaying = playback.isPlaying,
                            onPlay = { onPlayTrack(track, cloudTracks) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onAddToPlaylist = onAddToPlaylist?.let { cb -> { cb(track) } },
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            }
            1 -> {
                if (favorites.isEmpty()) {
                    item { EmptyLibraryNote("Tap the heart on any song to save it here.") }
                } else {
                    item {
                        LibraryPlayShuffleRow(
                            onPlayAll = { onPlayTrack(favorites.first(), favorites) },
                            onShuffle = {
                                val shuffled = favorites.shuffled()
                                onPlayTrack(shuffled.first(), shuffled)
                            }
                        )
                    }
                    items(favorites, key = { "fav_${it.id}" }) { track ->
                        TrackRow(
                            track = track,
                            isCurrent = playback.currentTrack?.streamOrUri == track.streamOrUri,
                            isPlaying = playback.isPlaying,
                            onPlay = { onPlayTrack(track, favorites) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onAddToPlaylist = onAddToPlaylist?.let { cb -> { cb(track) } },
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            }
            2 -> {
                if (playlists.isEmpty()) {
                    item { EmptyLibraryNote("Tap + to create a playlist or import a music folder.") }
                } else {
                    items(playlists, key = { it.id }) { pl ->
                        val plTracks = pl.trackIds.mapNotNull { id -> cloudTracks.firstOrNull { it.id == id } }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { plTracks.firstOrNull()?.let { onPlayTrack(it, plTracks) } }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.surfaceVariant,
                                modifier = Modifier.size(50.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.LibraryMusic,
                                    contentDescription = pl.name,
                                    tint = palette.onSurface,
                                    modifier = Modifier.padding(13.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    pl.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${pl.trackIds.size} songs • ${pl.source.lowercase().replaceFirstChar { it.uppercase() }}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.mutedText,
                                    maxLines = 1
                                )
                            }
                            IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                Icon(Icons.Rounded.Delete, "Delete playlist", tint = palette.mutedText, modifier = Modifier.size(19.dp))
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
            containerColor = palette.surface,
            title = { Text("New playlist", color = palette.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newPlName,
                        onValueChange = { newPlName = it },
                        label = { Text("Name") },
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
private fun ImportChip(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalAuraVisualConfig.current.palette
    Surface(
        shape = CircleShape,
        color = palette.surface.copy(alpha = 0.88f),
        border = BorderStroke(0.6.dp, palette.borderColor),
        modifier = modifier
            .height(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (label.startsWith("Scan") && !enabled) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = palette.primary)
            } else {
                Icon(icon, label, tint = palette.onSurface, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = palette.onSurface, maxLines = 1)
        }
    }
}

@Composable
private fun EmptyLibraryNote(tip: String) {
    val palette = LocalAuraVisualConfig.current.palette
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            Icons.Rounded.LibraryMusic,
            contentDescription = null,
            tint = palette.mutedText.copy(alpha = 0.6f),
            modifier = Modifier.size(34.dp)
        )
        Text(tip, style = MaterialTheme.typography.bodyMedium, color = palette.mutedText)
    }
}

@Composable
private fun LibraryPlayShuffleRow(
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit
) {
    val palette = LocalAuraVisualConfig.current.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = onPlayAll,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.primary,
                contentColor = palette.onPrimary
            ),
            modifier = Modifier.weight(1f).testTag("library_play_all_button")
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Play all", fontWeight = FontWeight.SemiBold)
        }
        Surface(
            shape = CircleShape,
            color = palette.surfaceVariant.copy(alpha = 0.82f),
            border = null,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onShuffle)
                .testTag("library_shuffle_button")
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = palette.onSurface, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Shuffle", style = MaterialTheme.typography.labelLarge, color = palette.onSurface)
            }
        }
    }
}
