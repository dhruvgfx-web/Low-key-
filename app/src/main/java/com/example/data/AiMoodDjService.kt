package com.example.data

import android.util.Log
import com.example.model.AiMoodPlaylistResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiMoodDjService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

class AiMoodDjService {

    private val moodPlaylistSchema = Schema.obj(
        properties = mapOf(
            "playlistName" to Schema.string(description = "Catchy Gen-Z playlist name under 40 chars"),
            "vibeSummary" to Schema.string(description = "Short vivid 1-2 sentence mood description"),
            "moodTag" to Schema.string(description = "1-2 word mood label"),
            "searchQueries" to Schema.array(
                items = Schema.string(),
                description = "5-6 music genre, vibe, or indie search queries for Audius discovery"
            )
        )
    )

    private fun jsonConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = moodPlaylistSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryJsonModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = jsonConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackJsonModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = jsonConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = textConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = textConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary Gemini model transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateMoodPlaylist(prompt: String): Result<AiMoodPlaylistResult> = try {
        val raw = runWithFallback(primaryJsonModel, fallbackJsonModel) { model ->
            val sb = StringBuilder()
            val fullPrompt = """
                You are Lowkey AI Mood DJ, a sharp Gen-Z music curator for Indian and global listeners.
                Understand Hindi, Hinglish, Punjabi, Haryanvi, Bollywood, Desi Hip-Hop, Indie, Lo-Fi, Phonk, and global vibes fluently.
                User mood request: "$prompt"
                Return JSON matching the schema with 5 concrete artist/vibe search queries suitable for finding matching tracks (such as Karan Aujla, Sidhu Moose Wala, Dhanda Nyoliwala, Masoom Sharma, Seedhe Maut, Arijit Singh, Anuv Jain, Hindi Lofi, or global equivalents) on Audius.
            """.trimIndent()
            model.generateContentStream(fullPrompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }
        if (raw.isBlank()) throw IllegalStateException("AI Mood DJ returned an empty response.")
        val json = JSONObject(raw)
        val queriesArr = json.optJSONArray("searchQueries")
        val queries = buildList {
            if (queriesArr != null) {
                for (i in 0 until queriesArr.length()) {
                    val q = queriesArr.optString(i).trim()
                    if (q.isNotBlank()) add(q)
                }
            }
        }
        Result.success(
            AiMoodPlaylistResult(
                playlistName = json.optString("playlistName").ifBlank { "Lowkey Mood Mix" },
                vibeSummary = json.optString("vibeSummary").ifBlank { "Curated soundwaves matched to your energy." },
                moodTag = json.optString("moodTag").ifBlank { "Curated" },
                searchQueries = queries.ifEmpty { listOf("lofi chill", "electronic neon") }
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "AI Mood DJ failed", e)
        Result.failure(e)
    }

    suspend fun translateOrExplainLyrics(
        title: String,
        artist: String,
        lyricsSnippet: String,
        targetLanguage: String
    ): Result<String> = try {
        val text = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val sb = StringBuilder()
            val taskLine = if (targetLanguage.equals("Romanize", ignoreCase = true)) {
                "Task: Provide clean phonetic Romanization (Latin-script pronunciation) for the lines below, plus a 1-line vibe summary."
            } else {
                "Task: Translate the lyrics mood/lines below into $targetLanguage (or explain clearly if already in $targetLanguage) and add a brief 2-line poetic meaning breakdown."
            }
            val prompt = """
                Song: "$title" by $artist.
                $taskLine
                Keep it crisp, modern, and readable.

                Lyrics:
                ${lyricsSnippet.take(1800)}
            """.trimIndent()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }
        if (text.isBlank()) throw IllegalStateException("No lyric insight returned.")
        Result.success(text.trim())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Lyric AI insight failed", e)
        Result.failure(e)
    }

    suspend fun generateWeeklyVibeRecap(
        minutesListened: Long,
        topArtists: List<String>,
        topGenres: List<String>,
        streakDays: Long
    ): Result<String> = try {
        val text = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val sb = StringBuilder()
            val prompt = """
                Write a playful, high-energy 3-sentence Gen-Z "Lowkey Sound Wrapped" roast/compliment for this listener:
                Minutes listened: $minutesListened
                Streak: $streakDays days
                Top artists: ${topArtists.take(5).joinToString(", ").ifBlank { "Just getting started" }}
                Top genres: ${topGenres.take(4).joinToString(", ").ifBlank { "Eclectic" }}
                Give them a cool 2-word Sonic Persona title on line 1.
            """.trimIndent()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }
        if (text.isBlank()) throw IllegalStateException("Empty vibe recap.")
        Result.success(text.trim())
    } catch (e: CancellationException) {
        throw e
        } catch (e: Exception) {
            Log.e(TAG, "Vibe recap failed", e)
            Result.failure(e)
        }

    suspend fun generateTasteRadioQueries(
        seedTitle: String,
        seedArtist: String,
        topArtists: List<String>,
        topClusters: List<String>
    ): Result<List<String>> = try {
        val raw = runWithFallback(primaryJsonModel, fallbackJsonModel) { model ->
            val sb = StringBuilder()
            val fullPrompt = """
                You are Lowkey's adaptive music taste engine for an Indian listener.
                Now playing: "$seedTitle" by $seedArtist.
                Listener's top artists: ${topArtists.take(5).joinToString(", ").ifBlank { "Just starting" }}.
                Listener's top vibes: ${topClusters.take(4).joinToString(", ").ifBlank { "Punjabi, Haryanvi, Desi Hip-Hop" }}.
                Return JSON matching the schema with 5 searchQueries representing artists and vibes that closely match the user's exact sound (e.g. if they listen to Dhanda Nyoliwala suggest Haryanvi/Masoom Sharma/Khasa Aala Chahar; if Karan Aujla/Sidhu Moose Wala suggest Punjabi trap/Shubh/AP Dhillon/Arjan Dhillon; if Arijit suggest Bollywood romantic/lo-fi).
            """.trimIndent()
            model.generateContentStream(fullPrompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }
        val json = JSONObject(raw)
        val arr = json.optJSONArray("searchQueries")
        val queries = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val q = arr.optString(i).trim()
                    if (q.isNotBlank()) add(q)
                }
            }
        }
        Result.success(queries)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Taste radio AI fallback unavailable", e)
        Result.failure(e)
    }
}
