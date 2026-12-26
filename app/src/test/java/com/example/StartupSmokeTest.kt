package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import com.example.media.PlaybackUiState
import com.example.model.CloudTrack
import com.example.model.PlayerSkinId
import com.example.model.UiState
import com.example.ui.player.NowPlayingScreen
import com.example.ui.theme.AuraTheme
import com.example.ui.theme.AuraVisualConfig
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StartupSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun clickAndAdvance(tag: String) {
        composeRule.onNodeWithTag(tag).assertExists()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(600)
        composeRule.waitForIdle()
    }

    @Test
    fun `launch directly to home and navigate all tabs and audio lab`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(1000)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_home").assertIsDisplayed()
        clickAndAdvance("home_eq_button")
        composeRule.onNodeWithTag("audiolab_back_button").assertIsDisplayed()
        clickAndAdvance("audiolab_back_button")

        clickAndAdvance("nav_discover")
        clickAndAdvance("nav_library")
        clickAndAdvance("nav_studio")
        clickAndAdvance("open_audiolab_row")
        composeRule.onNodeWithTag("audiolab_back_button").assertIsDisplayed()
        clickAndAdvance("audiolab_back_button")
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xhdpi")
class PlayerSkinsSmokeTest {

    @get:Rule
    val composeRule = androidx.compose.ui.test.junit4.createComposeRule()

    @Test
    fun `all 9 player skins render cleanly without crash`() {
        composeRule.mainClock.autoAdvance = false
        val demoTrack = CloudTrack(
            id = "t1",
            title = "Midnight Drive",
            artist = "Lowkey Artist",
            album = "Neon Nights",
            genre = "Synthwave",
            durationMs = 180_000L,
            source = "AUDIUS",
            streamOrUri = "https://example.com/stream"
        )
        val demoState = PlaybackUiState(
            currentTrack = demoTrack,
            queue = listOf(demoTrack),
            isPlaying = true,
            positionMs = 42_000L,
            durationMs = 180_000L
        )
        val skinState = androidx.compose.runtime.mutableStateOf(PlayerSkinId.GLASS)
        composeRule.setContent {
            AuraTheme(AuraVisualConfig()) {
                NowPlayingScreen(
                    state = demoState,
                    activeSkin = skinState.value,
                    lyricsState = UiState.Idle,
                    aiTranslationState = UiState.Idle,
                    isFavorite = false,
                    onSelectSkin = { skinState.value = it },
                    onDismiss = {},
                    onTogglePlay = {},
                    onNext = {},
                    onPrevious = {},
                    onSeek = {},
                    onToggleShuffle = {},
                    onCycleRepeat = {},
                    onToggleFavorite = {},
                    onTranslateLyrics = {},
                    onSetSleepTimer = {},
                    onToast = { _, _ -> }
                )
            }
        }
        PlayerSkinId.entries.forEach { skin ->
            composeRule.runOnUiThread { skinState.value = skin }
            composeRule.mainClock.advanceTimeBy(500)
            composeRule.onNodeWithTag("player_play_pause_button").assertIsDisplayed()
        }
    }

    @Test
    fun `vinyl turntable is default skin and rpm toggle updates speed multiplier`() {
        org.junit.Assert.assertEquals(PlayerSkinId.VINYL, PlayerSkinId.fromRaw(null))
        composeRule.mainClock.autoAdvance = false
        val demoTrack = CloudTrack(
            id = "t_vinyl",
            title = "Turntable Test",
            artist = "Lowkey DJ",
            durationMs = 200_000L,
            source = "AUDIUS",
            streamOrUri = "https://example.com/vinyl"
        )
        val demoState = PlaybackUiState(
            currentTrack = demoTrack,
            queue = listOf(demoTrack),
            isPlaying = true,
            positionMs = 30_000L,
            durationMs = 200_000L
        )
        var lastRpm = 1.0f
        composeRule.setContent {
            AuraTheme(AuraVisualConfig()) {
                NowPlayingScreen(
                    state = demoState,
                    activeSkin = PlayerSkinId.fromRaw(null),
                    lyricsState = UiState.Idle,
                    aiTranslationState = UiState.Idle,
                    isFavorite = false,
                    onSelectSkin = {},
                    onDismiss = {},
                    onTogglePlay = {},
                    onNext = {},
                    onPrevious = {},
                    onSeek = {},
                    onToggleShuffle = {},
                    onCycleRepeat = {},
                    onToggleFavorite = {},
                    onTranslateLyrics = {},
                    onSetSleepTimer = {},
                    onVinylRpmChanged = { lastRpm = it },
                    onToast = { _, _ -> }
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(300)
        composeRule.onNodeWithTag("dj_vinyl_turntable").assertIsDisplayed()
        composeRule.onNodeWithTag("vinyl_platter_scratch_surface").assertIsDisplayed()
        composeRule.onNodeWithTag("vinyl_tonearm_drag_handle").assertIsDisplayed()
        composeRule.onNodeWithTag("vinyl_rpm_toggle_button").assertIsDisplayed()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        composeRule.mainClock.advanceTimeBy(100)
        org.junit.Assert.assertEquals(1.35f, lastRpm, 0.01f)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IndianTasteEngineTest {

    @Test
    fun `learns Haryanvi and Punjabi taste, penalizes skips, and round-trips JSON`() {
        val engine = com.example.data.IndianTasteEngine()

        val dhanda = CloudTrack(id = "d1", title = "Russian Bandana", artist = "Dhanda Nyoliwala", genre = "Haryanvi", durationMs = 190_000L, streamOrUri = "https://example.com/d1")
        val masoom = CloudTrack(id = "m1", title = "Chambal K Dakku", artist = "Masoom Sharma", genre = "Haryanvi", durationMs = 180_000L, streamOrUri = "https://example.com/m1")
        val aujla = CloudTrack(id = "a1", title = "Tauba Tauba", artist = "Karan Aujla", genre = "Punjabi", durationMs = 200_000L, streamOrUri = "https://example.com/a1")
        val sidhu = CloudTrack(id = "s1", title = "295", artist = "Sidhu Moose Wala", genre = "Punjabi", durationMs = 240_000L, streamOrUri = "https://example.com/s1")
        val generic = CloudTrack(id = "g1", title = "Random Synth", artist = "Unknown DJ", genre = "Electronic", durationMs = 160_000L, streamOrUri = "https://example.com/g1")

        // Listener plays, completes, and likes Dhanda Nyoliwala -> Haryanvi should dominate
        engine.recordPlay(dhanda)
        engine.recordCompletion(dhanda, 180_000L)
        engine.recordLike(dhanda, true)

        val haryanviSnap = engine.snapshot()
        org.junit.Assert.assertEquals("Haryanvi", haryanviSnap.primaryCluster)
        org.junit.Assert.assertEquals("Dhanda Nyoliwala", haryanviSnap.topArtistAnchor)
        org.junit.Assert.assertTrue(engine.buildHomeQueries("For You").any { it.contains("Dhanda", ignoreCase = true) })

        val rankedAfterDhanda = engine.rankTracks(listOf(generic, masoom, dhanda))
        org.junit.Assert.assertEquals(dhanda.id, rankedAfterDhanda.first().id)
        org.junit.Assert.assertEquals(masoom.id, rankedAfterDhanda[1].id)

        // Skip generic track quickly -> drops below everything
        engine.recordSkip(generic, 4_000L)

        // Now heavily listen to Karan Aujla & Sidhu Moose Wala -> Punjabi boosts strongly
        repeat(3) {
            engine.recordPlay(aujla)
            engine.recordLike(aujla, true)
            engine.recordCompletion(sidhu, 220_000L)
        }
        val punjabiSnap = engine.snapshot()
        org.junit.Assert.assertEquals("Punjabi", punjabiSnap.primaryCluster)
        org.junit.Assert.assertTrue(punjabiSnap.topArtists.contains("Karan Aujla"))
        org.junit.Assert.assertTrue(punjabiSnap.totalSignals >= 10)

        // JSON persistence round-trip
        val savedJson = engine.toJsonString()
        val restored = com.example.data.IndianTasteEngine().apply { loadFromJson(savedJson) }
        val restoredSnap = restored.snapshot()
        org.junit.Assert.assertEquals(punjabiSnap.primaryCluster, restoredSnap.primaryCluster)
        org.junit.Assert.assertEquals(punjabiSnap.topArtistAnchor, restoredSnap.topArtistAnchor)
        org.junit.Assert.assertEquals(punjabiSnap.totalSignals, restoredSnap.totalSignals)
    }
}

