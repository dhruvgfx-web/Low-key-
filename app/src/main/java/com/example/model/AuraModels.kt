package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AuraTemplateId(
    val displayName: String,
    val tagline: String,
    val darkSurface: Boolean
) {
    AURA("Aura", "Liquid glass obsidian & violet glow", true),
    KINETIC("Kinetic", "Electric lime hyper neo-brutal deck", true),
    VELVET("Velvet", "Warm espresso hi-fi & amber brass", true),
    SONIX("Sonix", "Futuristic cyber cyan audio console", true),
    AMBER("Amber", "Warm charcoal magazine editorial", true),
    PEARL("Pearl", "Crisp daylight frosted minimalism", false),
    SAKURA("Sakura", "Dusk plum & rose coral aurora", true),
    ACID("Acid", "CRT phosphor emerald terminal", true);

    companion object {
        fun fromRaw(raw: String?): AuraTemplateId =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AURA
    }
}

enum class PlayerSkinId(
    val displayName: String,
    val description: String
) {
    GLASS("Liquid Glass", "Frosted chrome glass & live waveform aura"),
    VINYL("Vinyl Wave", "Spinning turntable & animated tonearm"),
    CASSETTE("Cassette", "Dual-reel retro magnetic tape deck"),
    CD_ARCHIVE("CD Archive", "Holographic jewel-case compact disc"),
    IPOD("Click Wheel", "Classic tactile iPod wheel & LCD"),
    KARAOKE("Flow Lyrics", "Synced karaoke, translate & romanize"),
    BEDSIDE("Bedside", "Minimal OLED nightstand clock mode"),
    POSTER("Poster", "Bold gallery editorial print layout"),
    ROYAL_FLUSH("Royal Flush", "Luxury Ace playing-card table frame");

    companion object {
        fun fromRaw(raw: String?): PlayerSkinId =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: GLASS
    }
}

enum class TrackSource {
    AUDIUS, LOCAL, SPOTIFY;

    companion object {
        fun fromRaw(raw: String?): TrackSource =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AUDIUS
    }
}

enum class CloudSyncStatus {
    SYNCED, METADATA_ONLY, LINKED;

    companion object {
        fun fromRaw(raw: String?): CloudSyncStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SYNCED
    }
}

enum class PlaylistSource {
    CUSTOM, AI_DJ, FOLDER, SPOTIFY, IMPORT;

    companion object {
        fun fromRaw(raw: String?): PlaylistSource =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CUSTOM
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Lowkey Listener",
    val email: String = "",
    val photoUrl: String = "",
    val templateId: String = AuraTemplateId.AURA.name,
    val playerSkinId: String = PlayerSkinId.GLASS.name,
    val blurIntensity: Double = 0.72,
    val cornerRadiusDp: Long = 22L,
    val glowEnabled: Boolean = true,
    val lyricScale: Double = 1.0,
    val spotifyConnected: Boolean = false,
    val spotifyDisplayName: String = "",
    val lastFmUsername: String = "",
    val discordStatusText: String = "Vibing on Lowkey",
    val dailyStreak: Long = 1L,
    val lastPlayedDate: String = "",
    val totalMinutesListened: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudTrack(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val genre: String = "",
    val durationMs: Long = 0L,
    val source: String = TrackSource.AUDIUS.name,
    val streamOrUri: String = "",
    val artworkUrl: String = "",
    val favorite: Boolean = false,
    val playCount: Long = 0L,
    val localFolderLabel: String = "",
    val cloudSyncStatus: String = CloudSyncStatus.SYNCED.name,
    val externalId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudPlaylist(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val coverUrl: String = "",
    val source: String = PlaylistSource.CUSTOM.name,
    val trackIds: List<String> = emptyList(),
    val moodTag: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AudioPreset(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "Flat Reference",
    val bandLevelsMb: List<Long> = listOf(0L, 0L, 0L, 0L, 0L),
    val bassBoostStrength: Long = 0L,
    val virtualizerStrength: Long = 0L,
    val playbackSpeed: Double = 1.0,
    val playbackPitch: Double = 1.0,
    val spatial8dEnabled: Boolean = false,
    val crossfadeSec: Long = 4L,
    val vinylCrackleEnabled: Boolean = false,
    val headphoneProfile: String = "Flat Studio",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ListeningLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val trackId: String = "",
    val title: String = "",
    val artist: String = "",
    val genre: String = "",
    val durationPlayedMs: Long = 0L,
    @ServerTimestamp val playedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LyricsCacheEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val syncedLrc: String = "",
    val plainText: String = "",
    val translationLang: String = "",
    val translatedText: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class LyricLine(
    val timeMs: Long,
    val text: String
)

data class AiMoodPlaylistResult(
    val playlistName: String,
    val vibeSummary: String,
    val moodTag: String,
    val searchQueries: List<String>
)

data class SpotifyProfile(
    val id: String,
    val displayName: String,
    val email: String = "",
    val imageUrl: String = ""
)

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
