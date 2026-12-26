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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.TasteSnapshot
import com.example.model.AuraTemplateId
import com.example.model.ListeningLog
import com.example.model.PlayerSkinId
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.components.AuraCard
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
    onOpenAudioLab: () -> Unit,
    onConnectSpotify: () -> Unit,
    onSyncSpotify: () -> Unit,
    onDisconnectSpotify: () -> Unit,
    onSaveSocialIntegrations: (String, String) -> Unit,
    onSyncListenBrainz: (String) -> Unit,
    onImportPlaylistText: (String, String) -> Unit,
    onGenerateWeeklyRecap: () -> Unit,
    onUpgradeFromGuest: () -> Unit,
    onSignOut: () -> Unit,
    tasteSnapshot: TasteSnapshot = TasteSnapshot(),
    onToggleAutoRadio: (Boolean) -> Unit = {},
    onStartSmartRadio: (String?) -> Unit = {},
    onResetTaste: () -> Unit = {}
) {
    val cfg = LocalAuraVisualConfig.current
    val palette = cfg.palette
    val context = LocalContext.current

    var radiusSlider by remember(profile.cornerRadiusDp) { mutableFloatStateOf(profile.cornerRadiusDp.toFloat()) }
    var lyricScaleSlider by remember(profile.lyricScale) { mutableFloatStateOf(profile.lyricScale.toFloat()) }
    var listenBrainzInput by remember(profile.lastFmUsername) { mutableStateOf(profile.lastFmUsername) }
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = palette.onBackground
            )
        }

        // Account row (clean Mochy style)
        item {
            AuraCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountCircle,
                        contentDescription = "Account",
                        tint = palette.onSurface,
                        modifier = Modifier.size(38.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isGuest) "Local Mode" else profile.displayName.ifBlank { "Lowkey Listener" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onSurface
                        )
                        Text(
                            text = if (isGuest) "Optional Google sign-in for cloud sync" else profile.email,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.mutedText
                        )
                    }
                    if (isGuest) {
                        Button(
                            onClick = onUpgradeFromGuest,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary
                            ),
                            modifier = Modifier.testTag("studio_guest_google_signin_button")
                        ) {
                            Text("Sign in", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        OutlinedButton(
                            onClick = onSignOut,
                            shape = CircleShape,
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, "Sign out", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Out")
                        }
                    }
                }
            }
        }

        // Audio Lab & EQ quick row
        item {
            AuraCard(onClick = onOpenAudioLab, modifier = Modifier.testTag("open_audiolab_row")) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Equalizer, "Audio Lab", tint = palette.primary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Audio Lab & Equalizer", style = MaterialTheme.typography.titleMedium, color = palette.onSurface)
                        Text("5-band EQ, AutoEq, bass boost, speed & 8D", style = MaterialTheme.typography.labelSmall, color = palette.mutedText)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Open", tint = palette.mutedText)
                }
            }
        }

        // Minimal Mochy-style Recommendations & Auto-play bubble
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = palette.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-play similar songs",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.onSurface
                            )
                            Text(
                                text = "Queue adapts automatically as you listen",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.mutedText
                            )
                        }
                        Switch(
                            checked = tasteSnapshot.autoRadioEnabled,
                            onCheckedChange = onToggleAutoRadio,
                            modifier = Modifier.testTag("studio_autoradio_switch")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onStartSmartRadio(null) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary
                            ),
                            modifier = Modifier.weight(1f).height(44.dp).testTag("studio_smart_radio_button")
                        ) {
                            Text("Play radio", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onResetTaste,
                            shape = CircleShape,
                            modifier = Modifier.height(44.dp).testTag("studio_reset_taste_button")
                        ) {
                            Text("Reset", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Player Skins (9 Mochy layouts)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Player Skins",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.mutedText
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlayerSkinId.entries.forEach { skin ->
                        val isSelected = profile.playerSkinId == skin.name
                        Surface(
                            modifier = Modifier
                                .width(142.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectSkin(skin) }
                                .testTag("studio_skin_${skin.name.lowercase()}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) palette.surfaceVariant else palette.surface,
                            border = BorderStroke(
                                if (isSelected) 1.2.dp else 0.7.dp,
                                if (isSelected) palette.primary else palette.borderColor
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = skin.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSelected) palette.primary else palette.onSurface,
                                        maxLines = 1
                                    )
                                    if (isSelected) {
                                        Icon(Icons.Rounded.CheckCircle, "Selected", tint = palette.primary, modifier = Modifier.size(15.dp))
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
            }
        }

        // Themes (8)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Themes",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.mutedText
                )
                AuraTemplateId.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { tid ->
                            val p = AuraPalettes.getValue(tid)
                            val active = cfg.templateId == tid
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectTemplate(tid) }
                                    .testTag("studio_template_${tid.name.lowercase()}"),
                                shape = RoundedCornerShape(12.dp),
                                color = p.surface,
                                border = BorderStroke(
                                    if (active) 1.4.dp else 0.7.dp,
                                    if (active) p.primary else palette.borderColor
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(p.primary)
                                        )
                                        Text(
                                            text = if (tid == AuraTemplateId.AURA) "Obsidian" else tid.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = p.onSurface
                                        )
                                    }
                                    if (active) {
                                        Icon(Icons.Rounded.CheckCircle, "Active", tint = p.primary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                }
            }
        }

        // Appearance tweaks
        item {
            AuraCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = palette.onSurface)
                    Text("Corner roundness • ${radiusSlider.toInt()}dp", style = MaterialTheme.typography.labelSmall, color = palette.mutedText)
                    Slider(
                        value = radiusSlider,
                        onValueChange = { radiusSlider = it },
                        onValueChangeFinished = {
                            onUpdateVisualTweaks(profile.blurIntensity.toFloat(), radiusSlider.toInt(), profile.glowEnabled, lyricScaleSlider)
                        },
                        valueRange = 8f..24f
                    )
                    Text(String.format(Locale.US, "Lyrics scale • %.2fx", lyricScaleSlider), style = MaterialTheme.typography.labelSmall, color = palette.mutedText)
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
                        Text("Ambient backdrop glow", style = MaterialTheme.typography.bodyLarge, color = palette.onSurface)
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

        // Spotify Connect (Free tier auto-match)
        item {
            AuraCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Spotify Connect (Free OK)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = palette.onSurface)
                    Text(
                        text = when {
                            spotifyConnected -> "Connected as ${profile.spotifyDisplayName.ifBlank { "Spotify User" }}. Tracks auto-match free streams on Lowkey."
                            spotifyConfigured -> "Sync playlists from any free Spotify account — no Premium required."
                            else -> "Add SPOTIFY_CLIENT_ID in Secrets (redirect: auramusic://callback) to sync Spotify playlists."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedText
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!spotifyConnected) {
                            Button(
                                onClick = onConnectSpotify,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
                                modifier = Modifier.weight(1f).height(46.dp).testTag("connect_spotify_button")
                            ) { Text("Connect Spotify") }
                        } else {
                            Button(
                                onClick = onSyncSpotify,
                                enabled = !isSyncingSpotify,
                                shape = CircleShape,
                                modifier = Modifier.weight(1f).height(46.dp)
                            ) {
                                if (isSyncingSpotify) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                else Text("Sync")
                            }
                            OutlinedButton(
                                onClick = onDisconnectSpotify,
                                shape = CircleShape,
                                modifier = Modifier.height(46.dp)
                            ) { Text("Unlink") }
                        }
                    }
                }
            }
        }

        // ListenBrainz (Free, No API Key) & Discord RPC
        item {
            AuraCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ListenBrainz (Free) & Discord RPC", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = palette.onSurface)
                    Text(
                        text = "Public ListenBrainz usernames work free with zero API key.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedText
                    )
                    OutlinedTextField(
                        value = listenBrainzInput,
                        onValueChange = { listenBrainzInput = it },
                        label = { Text("ListenBrainz username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = discordInput,
                        onValueChange = { discordInput = it },
                        label = { Text("Discord status") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val rpcPreview = "Listening to ${currentTrackTitle.ifBlank { "Lowkey" }} — ${currentTrackArtist.ifBlank { "Radio" }}"
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSyncListenBrainz(listenBrainzInput) },
                            enabled = listenBrainzInput.isNotBlank(),
                            shape = CircleShape,
                            modifier = Modifier.weight(1f).height(46.dp).testTag("sync_listenbrainz_button")
                        ) { Text("Import Listens", maxLines = 1) }
                        OutlinedButton(
                            onClick = { onSaveSocialIntegrations(listenBrainzInput, discordInput) },
                            shape = CircleShape,
                            modifier = Modifier.height(46.dp)
                        ) { Text("Save") }
                        OutlinedButton(
                            onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "$rpcPreview | $discordInput")
                                }
                                context.startActivity(Intent.createChooser(send, "Share Status"))
                            },
                            shape = CircleShape,
                            modifier = Modifier.height(46.dp)
                        ) { Icon(Icons.Rounded.Share, "Share", modifier = Modifier.size(16.dp)) }
                    }
                }
            }
        }

        // Playlist Importer
        item {
            AuraCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Import Playlist (M3U / CSV / Text)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = palette.onSurface)
                    OutlinedTextField(
                        value = importName,
                        onValueChange = { importName = it },
                        label = { Text("Playlist name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = importRaw,
                        onValueChange = { importRaw = it },
                        label = { Text("Paste 'Artist - Title' lines") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onImportPlaylistText(importName, importRaw)
                            importRaw = ""
                        },
                        enabled = importRaw.isNotBlank(),
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) { Text("Import Tracks") }
                }
            }
        }

        // Stats & Wrapped
        item {
            AuraCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Listening Stats", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = palette.onSurface)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatMiniCard("Minutes", "${profile.totalMinutesListened}", Modifier.weight(1f))
                        StatMiniCard("Streak", "${profile.dailyStreak}d", Modifier.weight(1f))
                        StatMiniCard("Plays", "${listeningLogs.size}", Modifier.weight(1f))
                    }
                    if (topGenres.isNotEmpty()) {
                        val maxVal = topGenres.maxOf { it.value }.coerceAtLeast(1)
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(88.dp)
                        ) {
                            val barW = (size.width - (topGenres.size - 1) * 14f) / topGenres.size.coerceAtLeast(1)
                            topGenres.forEachIndexed { i, (_, count) ->
                                val h = (count.toFloat() / maxVal) * (size.height - 12f)
                                drawRoundRect(
                                    color = if (i == 0) palette.primary else palette.mutedText.copy(alpha = 0.55f),
                                    topLeft = Offset(i * (barW + 14f), size.height - h),
                                    size = Size(barW, h.coerceAtLeast(10f)),
                                    cornerRadius = CornerRadius(10f, 10f)
                                )
                            }
                        }
                    }
                    if (weeklyRecapState is UiState.Success) {
                        Text(weeklyRecapState.data, style = MaterialTheme.typography.bodyMedium, color = palette.onSurface)
                    } else if (weeklyRecapState is UiState.Error) {
                        Text(weeklyRecapState.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    }
                    Button(
                        onClick = onGenerateWeeklyRecap,
                        enabled = weeklyRecapState !is UiState.Loading,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
                        modifier = Modifier.fillMaxWidth().height(46.dp).testTag("generate_recap_button")
                    ) {
                        if (weeklyRecapState is UiState.Loading) {
                            CircularProgressIndicator(Modifier.size(16.dp), color = palette.onPrimary, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, "Wrapped", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Generate AI Recap")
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
        shape = RoundedCornerShape(10.dp),
        color = palette.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = palette.onSurface)
            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.mutedText)
        }
    }
}
