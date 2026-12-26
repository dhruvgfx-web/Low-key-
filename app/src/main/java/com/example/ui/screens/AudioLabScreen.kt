package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.SpatialAudio
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.media.DEFAULT_HEADPHONE_PRESETS
import com.example.model.AudioPreset
import androidx.compose.ui.graphics.Color
import com.example.ui.components.AuraCard
import com.example.ui.components.LiveEqCurveCanvas
import com.example.ui.theme.LocalAuraVisualConfig
import java.util.Locale

@Composable
fun AudioLabScreen(
    currentPreset: AudioPreset,
    sleepTimerRemainingSec: Int,
    audioSessionId: Int,
    onApplyPresetLive: (AudioPreset) -> Unit,
    onSavePresetCloud: (AudioPreset) -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onBack: () -> Unit = {}
) {
    val palette = LocalAuraVisualConfig.current.palette
    var draft by remember(currentPreset) { mutableStateOf(currentPreset) }
    val bandLabels = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("audiolab_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = palette.onBackground
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Audio Lab & EQ", style = MaterialTheme.typography.headlineMedium, color = palette.onBackground)
                    Text(
                        text = if (audioSessionId > 0) "AudioFX active • Session #$audioSessionId" else "Play a song to engage live EQ",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedText
                    )
                }
            }
        }

        // Live Animated EQ Response Curve
        item {
            AuraCard(shimmerBorder = true, sheenSweep = true) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("LIVE FREQUENCY RESPONSE", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                        Text(
                            text = if (draft.spatial8dEnabled) "8D ORBIT ON" else draft.headphoneProfile.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondary
                        )
                    }
                    LiveEqCurveCanvas(
                        bandLevelsMb = draft.bandLevelsMb,
                        bassBoostStrength = draft.bassBoostStrength,
                        spatial8dEnabled = draft.spatial8dEnabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                    )
                }
            }
        }

        // AutoEq Headphone Presets
        item {
            AuraCard(accentBorder = true) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Headphones, "AutoEq", tint = palette.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("AutoEq Headphone Profiles", style = MaterialTheme.typography.titleLarge, color = palette.onSurface)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DEFAULT_HEADPHONE_PRESETS.forEach { hp ->
                            val selected = draft.headphoneProfile == hp.label
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val updated = draft.copy(
                                        name = hp.label,
                                        headphoneProfile = hp.label,
                                        bandLevelsMb = hp.bandsMb,
                                        bassBoostStrength = hp.bassBoost.toLong(),
                                        virtualizerStrength = hp.virtualizer.toLong()
                                    )
                                    draft = updated
                                    onApplyPresetLive(updated)
                                },
                                label = { Text(hp.label, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.primary,
                                    selectedLabelColor = palette.onPrimary
                                )
                            )
                        }
                    }
                }
            }
        }

        // 5-Band EQ
        item {
            AuraCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Equalizer, "EQ", tint = palette.secondary)
                        Spacer(Modifier.width(8.dp))
                        Text("5-Band Graphic Equalizer", style = MaterialTheme.typography.titleLarge, color = palette.onSurface)
                    }
                    bandLabels.forEachIndexed { idx, freq ->
                        val curVal = draft.bandLevelsMb.getOrNull(idx)?.toFloat() ?: 0f
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(freq, style = MaterialTheme.typography.labelMedium, color = palette.mutedText, modifier = Modifier.width(54.dp))
                            Slider(
                                value = curVal,
                                onValueChange = { nv ->
                                    val bands = draft.bandLevelsMb.toMutableList()
                                    while (bands.size < 5) bands.add(0L)
                                    bands[idx] = nv.toLong()
                                    val updated = draft.copy(bandLevelsMb = bands, headphoneProfile = "Custom")
                                    draft = updated
                                    onApplyPresetLive(updated)
                                },
                                valueRange = -1500f..1500f,
                                colors = SliderDefaults.colors(thumbColor = palette.primary, activeTrackColor = palette.primary),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = String.format(Locale.US, "%+.1fdB", curVal / 100f),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.onSurface,
                                modifier = Modifier.width(50.dp)
                            )
                        }
                    }
                }
            }
        }

        // Bass Boost & Virtualizer
        item {
            AuraCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Bass Boost • ${draft.bassBoostStrength / 10}%", style = MaterialTheme.typography.titleMedium, color = palette.onSurface)
                    Slider(
                        value = draft.bassBoostStrength.toFloat(),
                        onValueChange = {
                            val updated = draft.copy(bassBoostStrength = it.toLong())
                            draft = updated
                            onApplyPresetLive(updated)
                        },
                        valueRange = 0f..1000f
                    )
                    Text("Soundstage Virtualizer • ${draft.virtualizerStrength / 10}%", style = MaterialTheme.typography.titleMedium, color = palette.onSurface)
                    Slider(
                        value = draft.virtualizerStrength.toFloat(),
                        onValueChange = {
                            val updated = draft.copy(virtualizerStrength = it.toLong())
                            draft = updated
                            onApplyPresetLive(updated)
                        },
                        valueRange = 0f..1000f
                    )
                    Text(
                        text = "Crossmix Fade • ${if (draft.crossfadeSec <= 0L) "Off" else "${draft.crossfadeSec}s"}",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onSurface
                    )
                    Slider(
                        value = draft.crossfadeSec.toFloat(),
                        onValueChange = {
                            val updated = draft.copy(crossfadeSec = it.toLong())
                            draft = updated
                            onApplyPresetLive(updated)
                        },
                        valueRange = 0f..8f,
                        steps = 7
                    )
                }
            }
        }

        // Speed & Pitch (Slowed + Reverb / Nightcore)
        item {
            AuraCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Speed, "Speed", tint = palette.tertiary)
                        Spacer(Modifier.width(8.dp))
                        Text("Speed & Pitch Studio", style = MaterialTheme.typography.titleLarge, color = palette.onSurface)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            Triple("Slowed", 0.84, 0.88),
                            Triple("Normal", 1.0, 1.0),
                            Triple("Nightcore", 1.24, 1.18)
                        ).forEach { (label, spd, pt) ->
                            FilterChip(
                                selected = kotlin.math.abs(draft.playbackSpeed - spd) < 0.03,
                                onClick = {
                                    val updated = draft.copy(playbackSpeed = spd, playbackPitch = pt)
                                    draft = updated
                                    onApplyPresetLive(updated)
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                    Text(String.format(Locale.US, "Speed: %.2fx", draft.playbackSpeed), style = MaterialTheme.typography.labelMedium, color = palette.mutedText)
                    Slider(
                        value = draft.playbackSpeed.toFloat(),
                        onValueChange = {
                            val updated = draft.copy(playbackSpeed = it.toDouble())
                            draft = updated
                            onApplyPresetLive(updated)
                        },
                        valueRange = 0.5f..2.0f
                    )
                    Text(String.format(Locale.US, "Pitch: %.2fx", draft.playbackPitch), style = MaterialTheme.typography.labelMedium, color = palette.mutedText)
                    Slider(
                        value = draft.playbackPitch.toFloat(),
                        onValueChange = {
                            val updated = draft.copy(playbackPitch = it.toDouble())
                            draft = updated
                            onApplyPresetLive(updated)
                        },
                        valueRange = 0.5f..2.0f
                    )
                }
            }
        }

        // Spatial 8D + Vinyl Crackle + Sleep Timer
        item {
            AuraCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.SpatialAudio, "8D", tint = palette.secondary)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("8D Spatial Motion", style = MaterialTheme.typography.titleMedium, color = palette.onSurface)
                                Text("Ambient breathing stereo swell", style = MaterialTheme.typography.bodyMedium, color = palette.mutedText)
                            }
                        }
                        Switch(
                            checked = draft.spatial8dEnabled,
                            onCheckedChange = {
                                val updated = draft.copy(spatial8dEnabled = it)
                                draft = updated
                                onApplyPresetLive(updated)
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Album, "Vinyl", tint = palette.primary)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Analog Vinyl Crackle", style = MaterialTheme.typography.titleMedium, color = palette.onSurface)
                                Text("Live generated warm dust hiss", style = MaterialTheme.typography.bodyMedium, color = palette.mutedText)
                            }
                        }
                        Switch(
                            checked = draft.vinylCrackleEnabled,
                            onCheckedChange = {
                                val updated = draft.copy(vinylCrackleEnabled = it)
                                draft = updated
                                onApplyPresetLive(updated)
                            }
                        )
                    }
                    Text(
                        text = "Sleep Timer ${if (sleepTimerRemainingSec > 0) "(${sleepTimerRemainingSec / 60}m left)" else ""}",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "Off", 15 to "15m", 30 to "30m", 45 to "45m").forEach { (m, l) ->
                            FilterChip(
                                selected = false,
                                onClick = { onSetSleepTimer(m) },
                                label = { Text(l) }
                            )
                        }
                    }
                }
            }
        }

        // Save Preset to Cloud
        item {
            Button(
                onClick = { onSavePresetCloud(draft) },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_audio_preset_button")
            ) {
                Icon(Icons.Rounded.CloudDone, "Save preset")
                Spacer(Modifier.width(8.dp))
                Text("Sync Sound Signature to Cloud")
            }
        }
    }
}
