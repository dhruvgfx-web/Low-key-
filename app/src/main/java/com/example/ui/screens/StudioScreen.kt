package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ImportExport
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AuraTemplateId
import com.example.model.ListeningLog
import com.example.model.PlayerSkinId
import com.example.model.UiState
import com.example.model.UserProfile
import androidx.compose.ui.graphics.Color
import com.example.ui.components.AuraCard
import com.example.ui.components.AuraMotionCard
import com.example.ui.theme.AuraPalettes
import com.example.ui.theme.LocalAuraVisualConfig
import java.util.Locale

@Composable
fun StudioScreen(
    profile: UserProfile,
    listeningLogs: List<ListeningLog>,
    spotifyConfigured: Boolean,
    spotifyConnected: Boolean,
    isSyncingSpotify: Boolean,
    weeklyRecapState: UiState<String>,
    currentTrackTitle: String,
    currentTrackArtist: String,
    isGuest: Boolean,
    onSelectTemplate: (AuraTemplateId) -> Unit,
    onSelectSkin: (PlayerSkinId) -> Unit,
    onUpdateVisualTweaks: (Float, Int, Boolean, Float) -> Unit,
    onConnectSpotify: () -> Unit,
    onSyncSpotify: () -> Unit,
    onDisconnectSpotify: () -> Unit,
    onSaveSocialIntegrations: (String, String) -> Unit,
    onImportPlaylistText: (String, String) -> Unit,
    onGenerateWeeklyRecap: () -> Unit,
    onUpgradeFromGuest: () -> Unit,
    onSignOut: () -> Unit
) {
    val cfg = LocalAuraVisualConfig.current
    val palette = cfg.palette
    val context = LocalContext.current

    var radiusSlider by remember(profile.cornerRadiusDp) { mutableFloatStateOf(profile.cornerRadiusDp.toFloat()) }
    var lyricScaleSlider by remember(profile.lyricScale) { mutableFloatStateOf(profile.lyricScale.toFloat()) }
    var lastFmInput by remember(profile.lastFmUsername) { mutableStateOf(profile.lastFmUsername) }
    var discordInput by remember(profile.discordStatusText) { mutableStateOf(profile.discordStatusText) }
    var importName by remember { mutableStateOf("Imported Mix") }
    var importRaw by remember { mutableStateOf("") }

    val topGenres = remember(listeningLogs) {
        listeningLogs.groupingBy { it.genre.ifBlank { "Electronic" } }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(5)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Studio & Integrations", style = MaterialTheme.typography.headlineMedium, color = palette.onBackground)
                    Text(
                        if (isGuest) "Guest Mode • Everything saved locally" else profile.email.ifBlank { profile.displayName },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedText
                    )
                }
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, "Exit", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isGuest) "Leave" else "Exit")
                }
            }
        }

        if (isGuest) {
            item {
                AuraCard(shimmerBorder = true, sheenSweep = true) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Unlock Cloud Account Sync", style = MaterialTheme.typography.titleLarge, color = palette.onSurface)
                        Text(
                            "You're exploring Lowkey in Guest Mode. Sign in with Google anytime to back up your playlists, favorites, Audio Lab presets, and theme setups across devices.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.mutedText
                        )
                        Button(
                            onClick = onUpgradeFromGuest,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("studio_guest_google_signin_button")
                        ) {
                            Text("Sign in with Google", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 8 Design Templates Studio Gallery
        item {
            AuraCard(accentBorder = true) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Palette, "Templates", tint = palette.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("8 Design Templates", style = MaterialTheme.typography.titleLarge, color = palette.onSurface)
                    }
                    AuraTemplateId.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { tid ->
                                val p = AuraPalettes.getValue(tid)
                                val active = cfg.templateId == tid
                                AuraMotionCard(
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("studio_template_${tid.name.lowercase()}"),
                                    containerColor = p.surface,
                                    shimmerBorder = active,
                                    enableTilt = true,
                                    onClick = { onSelectTemplate(tid) }
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Box(Modifier.size(12.dp).clip(CircleShape).background(p.primary))
                                                Box(Modifier.size(12.dp).clip(CircleShape).background(p.secondary))
                                                Box(Modifier.size(12.dp).clip(CircleShape).background(p.tertiary))
                                            }
                                            if (active) {
                                                Icon(Icons.Rounded.CheckCircle, "Active", tint = p.primary, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Text(tid.displayName, style = MaterialTheme.typography.titleMedium, color = p.onSurface, fontWeight = FontWeight.Bold)
                                        Text(tid.tagline, style = MaterialTheme.typography.labelSmall, color = p.mutedText, maxLines = 2)
                                    }
                                }
                            }
                        }
                    }

                    Text("Player Skin Store (9 Mochy-Inspired Layouts)", style = MaterialTheme.typography.titleMedium, color = palette.onSurface)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PlayerSkinId.entries.forEach { skin ->
                            val isSelected = profile.playerSkinId == skin.name
                            AuraMotionCard(
                                modifier = Modifier
                                    .width(152.dp)
                                    .testTag("studio_skin_${skin.name.lowercase()}"),
                                containerColor = if (isSelected) palette.surfaceVariant else palette.surface,
                                shimmerBorder = isSelected,
                                enableTilt = true,
                                onClick = { onSelectSkin(skin) }
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = skin.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) palette.primary else palette.onSurface,
                                            maxLines = 1
                                        )
                                        if (isSelected) {
                                            Icon(Icons.Rounded.CheckCircle, "Selected", tint = palette.primary, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Text(
                                        text = skin.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.mutedText,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }

                    Text("Corner Roundness • ${radiusSlider.toInt()}dp", style = MaterialTheme.typography.labelMedium, color = palette.mutedText)
                    Slider(
                        value = radiusSlider,
                        onValueChange = { radiusSlider = it },
                        onValueChangeFinished = {
                            onUpdateVisualTweaks(profile.blurIntensity.toFloat(), radiusSlider.toInt(), profile.glowEnabled, lyricScaleSlider)
                        },
                        valueRange = 6f..32f
                    )
                    Text(String.format(Locale.US, "Lyrics Scale • %.2fx", lyricScaleSlider), style = MaterialTheme.typography.labelMedium, color = palette.mutedText)
                    Slider(
                        value = lyricScaleSlider,
                        onValueChange = { lyricScaleSlider = it },
                        onValueChangeFinished = {
                            onUpdateVisualTweaks(profile.blurIntensity.toFloat(), radiusSlider.toInt(), profile.glowEnabled, lyricScaleSlider)
                        },
                        valueRange = 0.85f..1.45f
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Ambient Neon Glow", style = MaterialTheme.typography.titleMedium, color = palette.onSurface)
                        Switch(
                            checked = profile.glowEnabled,
                            onCheckedChange = {
                                onUpdateVisualTweaks(profile.blurIntensity.toFloat(), radiusSlider.toInt(), it, lyricScaleSlider)
                            }
                        )
                    }
                }
            }
        }

        // Spotify OAuth PKCE Connect
        item {
            AuraCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Link, "Spotify", tint = palette.secondary)
                        Spacer(Modifier.width(8.dp))
                        Text("Spotify Account Connect", style = MaterialTheme.typography.titleLarge, color = palette.onSurface)
                    }
                    Text(
                        text = when {
                            spotifyConnected -> "Connected as ${profile.spotifyDisplayName.ifBlank { "Spotify User" }}. No Premium needed — playlists sync to Lowkey and auto-match free playable streams!"
                            spotifyConfigured -> "Works with FREE Spotify accounts (no Premium needed). Sync your playlists & saved tracks into Lowkey with auto-matched free streaming."
                            else -> "Works with FREE Spotify accounts (no Premium needed). Add SPOTIFY_CLIENT_ID in the AI Studio Secrets panel (redirect URI: auramusic://callback) to sync playlists."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedText
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!spotifyConnected) {
                            Button(
                                onClick = onConnectSpotify,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("connect_spotify_button")
                            ) {
                                Text("Connect Spotify")
                            }
                        } else {
                            Button(
                                onClick = onSyncSpotify,
                                enabled = !isSyncingSpotify,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                if (isSyncingSpotify) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                else Text("Sync Library")
                            }
                            OutlinedButton(
                                onClick = onDisconnectSpotify,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) { Text("Unlink") }
                        }
                    }
                }
            }
        }

        // Last.fm + Discord RPC
        item {
            AuraCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Last.fm & Discord Rich Presence", style = MaterialTheme.typography.titleLarge, color = palette.onSurface)
                    OutlinedTextField(
                        value = lastFmInput,
                        onValueChange = { lastFmInput = it },
                        label = { Text("Last.fm username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = discordInput,
                        onValueChange = { discordInput = it },
                        label = { Text("Discord RPC status line") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val rpcPreview = "Listening to ${currentTrackTitle.ifBlank { "Lowkey Mix" }} — ${currentTrackArtist.ifBlank { "Studio" }} • ${cfg.templateId.displayName} Skin"
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(rpcPreview, style = MaterialTheme.typography.labelMedium, color = palette.secondary, modifier = Modifier.padding(10.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSaveSocialIntegrations(lastFmInput, discordInput) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Save Profile") }
                        OutlinedButton(
                            onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "$rpcPreview | $discordInput")
                                }
                                context.startActivity(Intent.createChooser(send, "Share Now Playing Status"))
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Share, "Share status", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share")
                        }
                    }
                }
            }
        }

        // Playlist Importer (M3U / CSV / Text)
        item {
            AuraCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.ImportExport, "Importer", tint = palette.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Playlist Importer (M3U / CSV / Text)", style = MaterialTheme.typography.titleLarge, color = palette.onSurface)
                    }
                    OutlinedTextField(
                        value = importName,
                        onValueChange = { importName = it },
                        label = { Text("Target playlist name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = importRaw,
                        onValueChange = { importRaw = it },
                        label = { Text("Paste 'Artist - Title' lines, M3U, or CSV") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onImportPlaylistText(importName, importRaw)
                            importRaw = ""
                        },
                        enabled = importRaw.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Match & Import to Cloud") }
                }
            }
        }

        // Stats + Canvas Chart + AI Weekly Vibe Recap
        item {
            AuraCard(accentBorder = true) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Insights, "Stats", tint = palette.tertiary)
                        Spacer(Modifier.width(8.dp))
                        Text("Listening Stats & AI Wrapped", style = MaterialTheme.typography.titleLarge, color = palette.onSurface)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatMiniCard("Minutes", "${profile.totalMinutesListened}", Modifier.weight(1f))
                        StatMiniCard("Streak", "${profile.dailyStreak}d", Modifier.weight(1f))
                        StatMiniCard("Plays", "${listeningLogs.size}", Modifier.weight(1f))
                    }
                    if (topGenres.isNotEmpty()) {
                        val maxVal = topGenres.maxOf { it.value }.coerceAtLeast(1)
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                        ) {
                            val barW = (size.width - (topGenres.size - 1) * 18f) / topGenres.size.coerceAtLeast(1)
                            topGenres.forEachIndexed { i, (_, count) ->
                                val h = (count.toFloat() / maxVal) * (size.height - 16f)
                                drawRoundRect(
                                    color = if (i == 0) palette.primary else palette.secondary.copy(alpha = 0.78f),
                                    topLeft = Offset(i * (barW + 18f), size.height - h),
                                    size = Size(barW, h.coerceAtLeast(12f)),
                                    cornerRadius = CornerRadius(12f, 12f)
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            topGenres.forEach { (genre, _) ->
                                Text(genre.take(7), style = MaterialTheme.typography.labelSmall, color = palette.mutedText)
                            }
                        }
                    }
                    when (weeklyRecapState) {
                        is UiState.Success -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(weeklyRecapState.data, style = MaterialTheme.typography.bodyMedium, color = palette.onSurface, modifier = Modifier.padding(12.dp))
                            }
                        }
                        is UiState.Error -> {
                            Text(weeklyRecapState.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                        }
                        else -> Unit
                    }
                    Button(
                        onClick = onGenerateWeeklyRecap,
                        enabled = weeklyRecapState !is UiState.Loading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("generate_recap_button")
                    ) {
                        if (weeklyRecapState is UiState.Loading) {
                            CircularProgressIndicator(Modifier.size(18.dp), color = palette.onPrimary, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, "Wrapped", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Generate AI Vibe Wrapped")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMiniCard(label: String, value: String, modifier: Modifier = Modifier) {
    val palette = LocalAuraVisualConfig.current.palette
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = palette.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.mutedText)
        }
    }
}
