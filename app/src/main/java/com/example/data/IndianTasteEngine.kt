package com.example.data

import com.example.model.CloudTrack
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

data class TasteSnapshot(
    val primaryCluster: String = "Punjabi",
    val topClusters: List<String> = emptyList(),
    val topArtists: List<String> = emptyList(),
    val topArtistAnchor: String = "Karan Aujla",
    val totalSignals: Int = 0,
    val autoRadioEnabled: Boolean = true,
    val maturityLabel: String = "Learning"
)

/**
 * Self-learning online music taste algorithm tuned for Indian listeners
 * (Haryanvi, Punjabi, Desi Hip-Hop, Bollywood, Hindi Lo-Fi, Indian Indie, Phonk).
 * Updates continuously from plays, completions, skips, likes, playlist adds, and searches.
 */
class IndianTasteEngine {

    private val artistScores = LinkedHashMap<String, Float>()
    private val clusterScores = LinkedHashMap<String, Float>()
    private val skippedTrackKeys = LinkedHashSet<String>()
    private var totalSignals: Int = 0
    private var autoRadioEnabled: Boolean = true

    /** Indian artist similarity clusters for immediate next-track & taste expansion */
    private val indianClusters: Map<String, List<String>> = linkedMapOf(
        "Haryanvi" to listOf(
            "Dhanda Nyoliwala", "Masoom Sharma", "Khasa Aala Chahar",
            "Gulzaar Chhaniwala", "MC Square", "Sumit Parta",
            "Renuka Panwar", "Raju Punjabi", "Billa Sonipat Ala"
        ),
        "Punjabi" to listOf(
            "Karan Aujla", "Sidhu Moose Wala", "Shubh", "AP Dhillon",
            "Diljit Dosanjh", "Talwiinder", "Arjan Dhillon", "Prem Dhillon",
            "Gurinder Gill", "Chani Nattan", "Ikky", "Parmish Verma"
        ),
        "Desi Hip-Hop" to listOf(
            "Seedhe Maut", "KR\$NA", "Divine", "Raftaar", "Emiway Bantai",
            "Honey Singh", "Badshah", "MC Stan", "Karma", "Hanumankind",
            "Dino James", "Ikka", "King"
        ),
        "Bollywood" to listOf(
            "Arijit Singh", "Atif Aslam", "Jubin Nautiyal", "Darshan Raval",
            "Pritam", "Shreya Ghoshal", "Vishal-Shekhar", "B Praak",
            "Sonu Nigam", "Mohit Chauhan"
        ),
        "Hindi Lo-Fi" to listOf(
            "Hindi Lofi", "Arijit Lofi", "Bollywood Slowed Reverb",
            "Punjabi Lofi", "Late Night Hindi", "Lofi Flip India"
        ),
        "Indian Indie" to listOf(
            "Anuv Jain", "Prateek Kuhad", "Aditya Rikhari", "Ritviz",
            "When Chai Met Toast", "Zaeden", "The Local Train", "Bayaan"
        ),
        "Phonk" to listOf(
            "Phonk", "Drift Phonk", "Desi Phonk", "Gym Bass", "Brazilian Phonk"
        )
    )

    /** Keyword aliases so tracks/searches map cleanly to Indian clusters */
    private val clusterKeywords: Map<String, List<String>> = mapOf(
        "Haryanvi" to listOf("haryanvi", "haryanavi", "dhanda", "nyoliwala", "masoom", "khasa", "gulzaar", "sonipat", "jaat", "desi bass"),
        "Punjabi" to listOf("punjabi", "aujla", "sidhu", "moose", "moosewala", "shubh", "ap dhillon", "diljit", "talwiinder", "arjan", "prem dhillon", "gurinder", "bhangra", "punjab"),
        "Desi Hip-Hop" to listOf("desi hip hop", "dhh", "seedhe maut", "kr\$na", "krsna", "divine", "raftaar", "emiway", "honey singh", "badshah", "mc stan", "hanumankind", "hindi rap"),
        "Bollywood" to listOf("bollywood", "hindi song", "arijit", "atif", "jubin", "darshan", "pritam", "shreya", "b praak", "desi romantic"),
        "Hindi Lo-Fi" to listOf("hindi lofi", "hindi lo-fi", "lofi hindi", "slowed reverb", "bollywood lofi", "punjabi lofi", "chill hindi"),
        "Indian Indie" to listOf("indian indie", "anuv", "prateek", "kuhad", "aditya rikhari", "ritviz", "chai met toast", "local train", "indie hindi"),
        "Phonk" to listOf("phonk", "drift", "gym", "workout", "hard bass", "aggressive")
    )

    private fun artistKey(name: String): String = name.trim().lowercase(Locale.US)

    private fun trackKey(track: CloudTrack): String =
        track.externalId.ifBlank { track.streamOrUri.ifBlank { "${track.title}|${track.artist}" } }

    fun findClusterForTrack(track: CloudTrack): String {
        val hay = "${track.title} ${track.artist} ${track.album} ${track.genre}".lowercase(Locale.US)
        for ((cluster, kws) in clusterKeywords) {
            if (kws.any { it in hay }) return cluster
        }
        val g = track.genre.trim()
        return if (g.isNotBlank()) g else "Punjabi"
    }

    fun findClusterForQuery(query: String): String? {
        val q = query.trim().lowercase(Locale.US)
        for ((cluster, kws) in clusterKeywords) {
            if (kws.any { it in q }) return cluster
        }
        return null
    }

    fun findRelatedArtists(seedArtist: String, clusterHint: String? = null): List<String> {
        val key = artistKey(seedArtist)
        val matchedCluster = indianClusters.entries.firstOrNull { (cluster, artists) ->
            artists.any { artistKey(it) == key || key.contains(artistKey(it)) || artistKey(it).contains(key) } ||
                (clusterHint != null && cluster.equals(clusterHint, ignoreCase = true))
        }?.key ?: clusterHint ?: "Punjabi"

        return indianClusters[matchedCluster]
            .orEmpty()
            .filterNot { artistKey(it) == key }
    }

    fun recordPlay(track: CloudTrack) {
        bumpTrack(track, artistDelta = 1.6f, clusterDelta = 1.0f, relatedDelta = 0.55f)
        skippedTrackKeys.remove(trackKey(track))
    }

    fun recordCompletion(track: CloudTrack, playedMs: Long) {
        val dur = track.durationMs.coerceAtLeast(30_000L)
        val ratio = playedMs.toFloat() / dur.toFloat()
        when {
            ratio >= 0.6f || playedMs >= 90_000L -> {
                bumpTrack(track, artistDelta = 3.2f, clusterDelta = 1.8f, relatedDelta = 1.0f)
                skippedTrackKeys.remove(trackKey(track))
            }
            ratio >= 0.25f || playedMs >= 30_000L -> {
                bumpTrack(track, artistDelta = 1.2f, clusterDelta = 0.7f, relatedDelta = 0.35f)
            }
        }
    }

    fun recordSkip(track: CloudTrack, playedMs: Long) {
        if (playedMs < 1_000L || playedMs > 20_000L) return
        val aName = track.artist.trim()
        if (aName.isNotBlank()) {
            val prev = artistScores[aName] ?: 0f
            artistScores[aName] = (prev - 1.6f).coerceAtLeast(-6f)
        }
        val cluster = findClusterForTrack(track)
        clusterScores[cluster] = ((clusterScores[cluster] ?: 0f) - 0.6f).coerceAtLeast(-4f)
        skippedTrackKeys.add(trackKey(track))
        if (skippedTrackKeys.size > 60) {
            val first = skippedTrackKeys.first()
            skippedTrackKeys.remove(first)
        }
        totalSignals++
    }

    fun recordLike(track: CloudTrack, liked: Boolean) {
        if (liked) {
            bumpTrack(track, artistDelta = 4.5f, clusterDelta = 2.6f, relatedDelta = 1.3f)
            skippedTrackKeys.remove(trackKey(track))
        } else {
            bumpTrack(track, artistDelta = -2.2f, clusterDelta = -0.9f, relatedDelta = -0.3f)
        }
    }

    fun recordPlaylistAdd(track: CloudTrack) {
        bumpTrack(track, artistDelta = 3.5f, clusterDelta = 2.0f, relatedDelta = 1.0f)
    }

    fun recordSearch(query: String) {
        val q = query.trim()
        if (q.length < 3) return
        val lower = q.lowercase(Locale.US)
        val matchedCluster = findClusterForQuery(lower)
        if (matchedCluster != null) {
            clusterScores[matchedCluster] = (clusterScores[matchedCluster] ?: 0f) + 2.2f
        }
        indianClusters.values.flatten().forEach { artist ->
            val aLow = artistKey(artist)
            if (lower.contains(aLow) || (aLow.length >= 5 && aLow.split(" ").first().length >= 4 && lower.contains(aLow.split(" ").first()))) {
                artistScores[artist] = (artistScores[artist] ?: 0f) + 2.8f
                findRelatedArtists(artist, matchedCluster).take(4).forEach { rel ->
                    artistScores[rel] = (artistScores[rel] ?: 0f) + 0.9f
                }
            }
        }
        totalSignals++
    }

    private fun bumpTrack(track: CloudTrack, artistDelta: Float, clusterDelta: Float, relatedDelta: Float) {
        val cluster = findClusterForTrack(track)
        clusterScores[cluster] = ((clusterScores[cluster] ?: 0f) + clusterDelta).coerceIn(-6f, 120f)
        val matchedKnownArtist = matchKnownIndianArtist("${track.artist} ${track.title}")
        val primaryArtist = matchedKnownArtist ?: track.artist.trim().ifBlank { return }
        artistScores[primaryArtist] = ((artistScores[primaryArtist] ?: 0f) + artistDelta).coerceIn(-6f, 120f)
        if (matchedKnownArtist != null) {
            findRelatedArtists(matchedKnownArtist, cluster).take(4).forEach { rel ->
                artistScores[rel] = ((artistScores[rel] ?: 0f) + relatedDelta).coerceIn(-4f, 60f)
            }
        }
        totalSignals++
    }

    private fun matchKnownIndianArtist(text: String): String? {
        val lower = text.lowercase(Locale.US)
        return indianClusters.values.flatten().firstOrNull { artist ->
            val aLow = artistKey(artist)
            lower.contains(aLow)
        }
    }

    fun setAutoRadioEnabled(enabled: Boolean) {
        autoRadioEnabled = enabled
    }

    fun reset() {
        artistScores.clear()
        clusterScores.clear()
        skippedTrackKeys.clear()
        totalSignals = 0
    }

    fun snapshot(): TasteSnapshot {
        val sortedClusters = clusterScores.entries
            .filter { it.value > 0f }
            .sortedByDescending { it.value }
            .map { it.key }
        val sortedArtists = artistScores.entries
            .filter { it.value > 0f }
            .sortedByDescending { it.value }
            .map { it.key }

        val primaryCluster = sortedClusters.firstOrNull() ?: timeOfDayDefaultCluster()
        val anchor = sortedArtists.firstOrNull()
            ?: indianClusters[primaryCluster]?.firstOrNull()
            ?: "Karan Aujla"

        val maturity = when {
            totalSignals >= 20 -> "Dialed In"
            totalSignals >= 10 -> "Trained"
            totalSignals >= 4 -> "Tuning In"
            else -> "Learning"
        }

        return TasteSnapshot(
            primaryCluster = primaryCluster,
            topClusters = sortedClusters.take(4).ifEmpty { listOf("Punjabi", "Haryanvi", "Desi Hip-Hop") },
            topArtists = sortedArtists.take(6).ifEmpty { listOf("Karan Aujla", "Dhanda Nyoliwala", "Sidhu Moose Wala", "Seedhe Maut") },
            topArtistAnchor = anchor,
            totalSignals = totalSignals,
            autoRadioEnabled = autoRadioEnabled,
            maturityLabel = maturity
        )
    }

    private fun timeOfDayDefaultCluster(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 22..23, in 0..5 -> "Hindi Lo-Fi"
            in 16..21 -> "Punjabi"
            in 6..11 -> "Bollywood"
            else -> "Desi Hip-Hop"
        }
    }

    /**
     * Scores and orders tracks to match the listener's learned Indian Taste DNA.
     */
    fun rankTracks(tracks: List<CloudTrack>, seedArtist: String? = null): List<CloudTrack> {
        val timeBoostCluster = timeOfDayDefaultCluster()
        val seedRelated = seedArtist?.let { findRelatedArtists(it).map(::artistKey).toSet() } ?: emptySet()
        return tracks.sortedByDescending { track ->
            var score = 0f
            val hay = "${track.title} ${track.artist}".lowercase(Locale.US)
            val cluster = findClusterForTrack(track)
            score += (clusterScores[cluster] ?: 0f) * 1.15f
            if (cluster.equals(timeBoostCluster, ignoreCase = true)) score += 1.4f
            artistScores.forEach { (artist, weight) ->
                if (hay.contains(artistKey(artist))) score += weight * 1.4f
            }
            if (seedArtist != null && hay.contains(artistKey(seedArtist))) score += 5f
            if (seedRelated.any { hay.contains(it) }) score += 2.6f
            if (track.favorite) score += 2.2f
            if (trackKey(track) in skippedTrackKeys) score -= 5.5f
            score
        }
    }

    /**
     * Produces concrete Indian-first search queries for Audius discovery based on selected tab & learned taste.
     */
    fun buildHomeQueries(genre: String): List<String> {
        val snap = snapshot()
        return when (genre) {
            "For You" -> {
                if (totalSignals >= 3) {
                    buildList {
                        snap.topArtists.take(2).forEach { add(it) }
                        addAll(findRelatedArtists(snap.topArtistAnchor, snap.primaryCluster).take(2))
                        add(snap.primaryCluster)
                    }.distinct().take(4)
                } else {
                    listOf("Karan Aujla", "Dhanda Nyoliwala", "Sidhu Moose Wala", "Hindi Lofi")
                }
            }
            "Punjabi" -> listOf("Karan Aujla", "Sidhu Moose Wala", "Punjabi", "Shubh")
            "Haryanvi" -> listOf("Dhanda Nyoliwala", "Haryanvi", "Masoom Sharma", "Haryanvi bass")
            "Desi Hip-Hop" -> listOf("Seedhe Maut", "Desi Hip Hop", "Divine", "Honey Singh")
            "Bollywood" -> listOf("Arijit Singh", "Bollywood", "Hindi remix", "Atif Aslam")
            "Hindi Lo-Fi" -> listOf("Hindi Lofi", "Bollywood lofi", "Arijit slowed", "Punjabi lofi")
            "Indian Indie" -> listOf("Anuv Jain", "Prateek Kuhad", "Indian indie", "Ritviz")
            "Phonk" -> listOf("Desi phonk", "Drift phonk", "Phonk gym")
            else -> emptyList()
        }
    }

    fun buildSimilarQueries(seedTrack: CloudTrack?): List<String> {
        val snap = snapshot()
        if (seedTrack == null) {
            return buildHomeQueries("For You")
        }
        val cluster = findClusterForTrack(seedTrack)
        val matchedKnown = matchKnownIndianArtist("${seedTrack.artist} ${seedTrack.title}")
        val related = findRelatedArtists(matchedKnown ?: seedTrack.artist, cluster)
        return buildList {
            if (matchedKnown != null) add(matchedKnown)
            addAll(related.take(3))
            add(cluster)
            if (snap.topArtists.isNotEmpty()) add(snap.topArtists.first())
        }.distinct().take(4)
    }

    fun isIndianFilter(genre: String): Boolean =
        genre == "For You" || genre in indianClusters.keys

    fun toJsonString(): String = runCatching {
        JSONObject().apply {
            put("totalSignals", totalSignals)
            put("autoRadioEnabled", autoRadioEnabled)
            put("artists", JSONObject().apply {
                artistScores.entries.sortedByDescending { it.value }.take(60).forEach { (k, v) -> put(k, v.toDouble()) }
            })
            put("clusters", JSONObject().apply {
                clusterScores.forEach { (k, v) -> put(k, v.toDouble()) }
            })
            put("skips", JSONArray().apply {
                skippedTrackKeys.take(60).forEach { put(it) }
            })
        }.toString()
    }.getOrDefault("")

    fun loadFromJson(raw: String?) {
        if (raw.isNullOrBlank()) return
        runCatching {
            val root = JSONObject(raw)
            totalSignals = root.optInt("totalSignals", 0)
            autoRadioEnabled = root.optBoolean("autoRadioEnabled", true)
            artistScores.clear()
            root.optJSONObject("artists")?.let { a ->
                a.keys().forEach { k -> artistScores[k] = a.optDouble(k, 0.0).toFloat() }
            }
            clusterScores.clear()
            root.optJSONObject("clusters")?.let { c ->
                c.keys().forEach { k -> clusterScores[k] = c.optDouble(k, 0.0).toFloat() }
            }
            skippedTrackKeys.clear()
            root.optJSONArray("skips")?.let { s ->
                for (i in 0 until s.length()) {
                    val v = s.optString(i)
                    if (v.isNotBlank()) skippedTrackKeys.add(v)
                }
            }
        }
    }

    companion object {
        val HOME_MOOD_PILLS = listOf(
            "For You", "Punjabi", "Haryanvi", "Desi Hip-Hop",
            "Bollywood", "Hindi Lo-Fi", "Indian Indie", "Phonk",
            "Electronic", "Pop", "R&B/Soul"
        )
    }
}
