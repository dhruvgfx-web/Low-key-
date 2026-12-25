package com.example.media

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.util.Log
import com.example.model.AudioPreset

data class HeadphonePreset(
    val id: String,
    val label: String,
    val subtitle: String,
    val bandsMb: List<Long>,
    val bassBoost: Int,
    val virtualizer: Int
)

val DEFAULT_HEADPHONE_PRESETS = listOf(
    HeadphonePreset("flat", "Flat Studio", "Neutral reference", listOf(0, 0, 0, 0, 0), 0, 0),
    HeadphonePreset("xm5", "Sony XM5", "Clean tight low-end", listOf(-120, 80, 180, 260, 180), 220, 280),
    HeadphonePreset("airpods", "AirPods Pro", "Warm vocal lift", listOf(180, 100, 140, 260, 200), 300, 320),
    HeadphonePreset("basshead", "Basshead", "Deep sub-bass punch", listOf(650, 420, 40, -60, 140), 760, 240),
    HeadphonePreset("vshape", "V-Shape Club", "Sparkle & slam", listOf(450, 120, -180, 220, 480), 500, 420),
    HeadphonePreset("vocal", "Vocal Clarity", "Crisp lyrics & air", listOf(-100, 60, 380, 420, 180), 80, 180),
    HeadphonePreset("lofi", "Warm Cassette", "Soft analog rolloff", listOf(280, 240, 60, -180, -360), 320, 450)
)

class AudioLabEngine {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var boundSessionId: Int = -1

    fun attachToSession(sessionId: Int) {
        if (sessionId <= 0 || sessionId == boundSessionId) return
        release()
        boundSessionId = sessionId
        try {
            equalizer = Equalizer(0, sessionId).apply { enabled = true }
        } catch (e: Exception) {
            Log.w("AudioLab", "Equalizer unavailable on this audio device: ${e.message}")
        }
        try {
            bassBoost = BassBoost(0, sessionId).apply { enabled = true }
        } catch (e: Exception) {
            Log.w("AudioLab", "BassBoost unavailable: ${e.message}")
        }
        try {
            virtualizer = Virtualizer(0, sessionId).apply { enabled = true }
        } catch (e: Exception) {
            Log.w("AudioLab", "Virtualizer unavailable: ${e.message}")
        }
    }

    fun applyPreset(preset: AudioPreset) {
        equalizer?.let { eq ->
            try {
                val range = eq.bandLevelRange
                val minLv = range[0].toInt()
                val maxLv = range[1].toInt()
                val count = eq.numberOfBands.toInt()
                for (i in 0 until count) {
                    val target = preset.bandLevelsMb.getOrNull(i)?.toInt() ?: 0
                    eq.setBandLevel(i.toShort(), target.coerceIn(minLv, maxLv).toShort())
                }
            } catch (e: Exception) {
                Log.w("AudioLab", "Failed to apply EQ bands: ${e.message}")
            }
        }
        bassBoost?.let { bb ->
            try {
                if (bb.strengthSupported) {
                    bb.setStrength(preset.bassBoostStrength.toInt().coerceIn(0, 1000).toShort())
                }
            } catch (e: Exception) {
                Log.w("AudioLab", "BassBoost set failed: ${e.message}")
            }
        }
        virtualizer?.let { vt ->
            try {
                if (vt.strengthSupported) {
                    vt.setStrength(preset.virtualizerStrength.toInt().coerceIn(0, 1000).toShort())
                }
            } catch (e: Exception) {
                Log.w("AudioLab", "Virtualizer set failed: ${e.message}")
            }
        }
    }

    fun release() {
        try { equalizer?.release() } catch (_: Exception) {}
        try { bassBoost?.release() } catch (_: Exception) {}
        try { virtualizer?.release() } catch (_: Exception) {}
        equalizer = null
        bassBoost = null
        virtualizer = null
        boundSessionId = -1
    }
}
