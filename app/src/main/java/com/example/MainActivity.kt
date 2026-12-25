package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.model.AuraTemplateId
import com.example.model.PlayerSkinId
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.signOutUser
import com.example.ui.components.AuraVfxBackground
import com.example.ui.components.MiniPlayerBar
import com.example.ui.player.NowPlayingScreen
import com.example.ui.screens.AudioLabScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.AuraTheme
import com.example.ui.theme.AuraVisualConfig
import com.example.ui.theme.LocalAuraVisualConfig
import com.example.viewmodel.AuraViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

private data class NavTab(val label: String, val icon: ImageVector, val testTag: String)

private val AURA_TABS = listOf(
    NavTab("Home", Icons.Rounded.Home, "nav_home"),
    NavTab("Discover", Icons.Rounded.AutoAwesome, "nav_discover"),
    NavTab("Library", Icons.Rounded.LibraryMusic, "nav_library"),
    NavTab("Lab", Icons.Rounded.Equalizer, "nav_lab"),
    NavTab("Studio", Icons.Rounded.Palette, "nav_studio")
)

class MainActivity : ComponentActivity() {
    private val pendingSpotifyUri = MutableStateFlow<android.net.Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must configure App Check with launch intent before setContent, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        captureSpotifyRedirect(intent)

        setContent {
            AuraAppRoot(spotifyCallbackFlow = pendingSpotifyUri, onConsumeCallback = { pendingSpotifyUri.value = null })
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureSpotifyRedirect(intent)
    }

    private fun captureSpotifyRedirect(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "auramusic" && data.host == "callback") {
            pendingSpotifyUri.value = data
        }
    }
}

@Composable
private fun AuraAppRoot(
    spotifyCallbackFlow: StateFlow<android.net.Uri?>,
    onConsumeCallback: () -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isGuestMode by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) isGuestMode = false
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val activeKey = when {
        currentUser != null -> "user:${currentUser!!.uid}"
        isGuestMode -> "guest_local"
        else -> "auth_gate"
    }

    Crossfade(
        targetState = activeKey,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "root_auth_transition"
    ) { target ->
        if (target == "auth_gate") {
            AuraTheme(AuraVisualConfig()) {
                AuthScreen(
                    onAuthSuccess = {
                        isGuestMode = false
                        currentUser = Firebase.auth.currentUser
                    },
                    onContinueAsGuest = { isGuestMode = true }
                )
            }
        } else {
            val isGuest = target == "guest_local"
            val uid = if (isGuest) "guest_local" else target.removePrefix("user:")
            key(target) {
                AuraAuthenticatedShell(
                    userId = uid,
                    isGuest = isGuest,
                    spotifyCallbackFlow = spotifyCallbackFlow,
                    onConsumeCallback = onConsumeCallback,
                    onSignedOut = {
                        isGuestMode = false
                        currentUser = null
                    },
                    onGoogleAuthCompleted = {
                        isGuestMode = false
                        currentUser = Firebase.auth.currentUser
                    }
                )
            }
        }
    }
}

@Composable
private fun AuraAuthenticatedShell(
    userId: String,
    isGuest: Boolean,
    spotifyCallbackFlow: StateFlow<android.net.Uri?>,
    onConsumeCallback: () -> Unit,
    onSignedOut: () -> Unit,
    onGoogleAuthCompleted: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as android.app.Application
    val vm: AuraViewModel = viewModel(
        key = "${userId}_$isGuest",
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                AuraViewModel(app, userId, isGuest = isGuest) as T
        }
    )

    val profile by vm.profile.collectAsStateWithLifecycle()
    val playback by vm.playback.collectAsStateWithLifecycle()
    val cloudTracks by vm.cloudTracks.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val trendingState by vm.trendingState.collectAsStateWithLifecycle()
    val selectedGenre by vm.selectedGenre.collectAsStateWithLifecycle()
    val searchState by vm.searchState.collectAsStateWithLifecycle()
    val lyricsStatus by vm.lyricsStatus.collectAsStateWithLifecycle()
    val aiTranslationState by vm.aiTranslationState.collectAsStateWithLifecycle()
    val aiMoodState by vm.aiMoodState.collectAsStateWithLifecycle()
    val weeklyRecapState by vm.weeklyRecapState.collectAsStateWithLifecycle()
    val listeningLogs by vm.listeningLogs.collectAsStateWithLifecycle()
    val isScanningFolder by vm.isScanningFolder.collectAsStateWithLifecycle()
    val isSyncingSpotify by vm.isSyncingSpotify.collectAsStateWithLifecycle()
    val toast by vm.toast.collectAsStateWithLifecycle()
    val callbackUri by spotifyCallbackFlow.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var isPlayerExpanded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(callbackUri) {
        callbackUri?.let {
            vm.handleSpotifyCallbackUri(it)
            onConsumeCallback()
        }
    }

    LaunchedEffect(toast) {
        toast?.let {
            snackbarHostState.showSnackbar(it.message)
            vm.consumeToast()
        }
    }

    val activeConfig = AuraVisualConfig(
        templateId = AuraTemplateId.fromRaw(profile.templateId),
        cornerRadiusDp = profile.cornerRadiusDp.toInt().coerceIn(6, 32),
        blurIntensity = profile.blurIntensity.toFloat().coerceIn(0f, 1f),
        glowEnabled = profile.glowEnabled,
        lyricScale = profile.lyricScale.toFloat().coerceIn(0.8f, 1.5f)
    )

    val triggerGoogleUpgrade: () -> Unit = {
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = onGoogleAuthCompleted,
            onAuthError = { msg -> vm.emitToast(msg, true) },
            onAuthCancelled = {}
        )
    }

    AuraTheme(activeConfig) {
        val palette = LocalAuraVisualConfig.current.palette
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 680.dp

            AuraVfxBackground(isPlaying = playback.isPlaying) {
                Scaffold(
                    containerColor = Color.Transparent,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets.statusBars,
                    bottomBar = {
                        if (!useRail && !isPlayerExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(palette.background.copy(alpha = 0.78f))
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                            ) {
                                AnimatedVisibility(
                                    visible = playback.currentTrack != null,
                                    enter = slideInVertically(
                                        initialOffsetY = { it },
                                        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow)
                                    ) + fadeIn(),
                                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                                ) {
                                    MiniPlayerBar(
                                        state = playback,
                                        onExpand = { isPlayerExpanded = true },
                                        onTogglePlay = vm.playbackController::togglePlayPause,
                                        onNext = { vm.playbackController.playNext() }
                                    )
                                }
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                        .clip(RoundedCornerShape(28.dp)),
                                    shape = RoundedCornerShape(28.dp),
                                    color = palette.surface.copy(alpha = 0.88f),
                                    border = BorderStroke(1.dp, palette.borderColor.copy(alpha = 0.35f)),
                                    shadowElevation = 12.dp
                                ) {
                                    NavigationBar(
                                        containerColor = Color.Transparent,
                                        tonalElevation = 0.dp
                                    ) {
                                        AURA_TABS.forEachIndexed { idx, tab ->
                                            NavigationBarItem(
                                                selected = selectedTab == idx,
                                                onClick = { selectedTab = idx },
                                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                                label = { Text(tab.label) },
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = palette.onPrimary,
                                                    selectedTextColor = palette.primary,
                                                    indicatorColor = palette.primary,
                                                    unselectedIconColor = palette.mutedText,
                                                    unselectedTextColor = palette.mutedText
                                                ),
                                                modifier = Modifier.testTag(tab.testTag)
                                            )
                                        }
                                    }
                                }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = palette.surface.copy(alpha = 0.86f),
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            AURA_TABS.forEachIndexed { idx, tab ->
                                NavigationRailItem(
                                    selected = selectedTab == idx,
                                    onClick = { selectedTab = idx },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        AnimatedContent(
                            targetState = selectedTab,
                            transitionSpec = {
                                val forward = targetState > initialState
                                (slideInHorizontally(
                                    animationSpec = tween(290, easing = FastOutSlowInEasing),
                                    initialOffsetX = { w -> if (forward) w / 4 else -w / 4 }
                                ) + fadeIn(tween(240)) + scaleIn(
                                    initialScale = 0.97f,
                                    animationSpec = tween(290, easing = FastOutSlowInEasing)
                                )) togetherWith (slideOutHorizontally(
                                    animationSpec = tween(240, easing = FastOutSlowInEasing),
                                    targetOffsetX = { w -> if (forward) -w / 5 else w / 5 }
                                ) + fadeOut(tween(180)) + scaleOut(
                                    targetScale = 0.97f,
                                    animationSpec = tween(240)
                                ))
                            },
                            label = "main_tab_transition"
                        ) { tab ->
                            when (tab) {
                                0 -> HomeScreen(
                                    profile = profile,
                                    playback = playback,
                                    trendingState = trendingState,
                                    cloudTracks = cloudTracks,
                                    isGuest = isGuest,
                                    onSelectTemplate = vm::setTemplate,
                                    onPlayTrack = vm::playTrack,
                                    onToggleFavorite = vm::toggleFavorite,
                                    onOpenDiscoverAi = { selectedTab = 1 },
                                    onQuickGenre = { genre ->
                                        vm.loadTrending(genre)
                                        selectedTab = 1
                                    },
                                    onOpenStudioTemplates = { selectedTab = 4 },
                                    onRetryTrending = { vm.loadTrending(selectedGenre) },
                                    onUpgradeFromGuest = triggerGoogleUpgrade
                                )
                                1 -> DiscoverScreen(
                                    playback = playback,
                                    selectedGenre = selectedGenre,
                                    trendingState = trendingState,
                                    searchState = searchState,
                                    aiMoodState = aiMoodState,
                                    onSelectGenre = vm::loadTrending,
                                    onSearch = vm::searchMusic,
                                    onGenerateAiMood = vm::runAiMoodDj,
                                    onPlayTrack = vm::playTrack,
                                    onToggleFavorite = vm::toggleFavorite
                                )
                                2 -> LibraryScreen(
                                    playback = playback,
                                    cloudTracks = cloudTracks,
                                    playlists = playlists,
                                    isScanningFolder = isScanningFolder,
                                    isGuest = isGuest,
                                    onConnectFolderUri = vm::connectMusicFolder,
                                    onPickAudioFiles = vm::importPickedAudioFiles,
                                    onScanMediaStore = vm::scanDeviceMediaStore,
                                    onPlayTrack = vm::playTrack,
                                    onToggleFavorite = vm::toggleFavorite,
                                    onCreatePlaylist = { n, d -> vm.createPlaylist(n, d) },
                                    onDeletePlaylist = vm::deletePlaylist
                                )
                                3 -> AudioLabScreen(
                                    currentPreset = playback.audioPreset,
                                    sleepTimerRemainingSec = playback.sleepTimerRemainingSec,
                                    audioSessionId = playback.audioSessionId,
                                    onApplyPresetLive = vm.playbackController::updateAudioPreset,
                                    onSavePresetCloud = vm::saveAudioPreset,
                                    onSetSleepTimer = vm.playbackController::startSleepTimer
                                )
                                4 -> StudioScreen(
                                    profile = profile,
                                    listeningLogs = listeningLogs,
                                    spotifyConfigured = vm.spotifyManager.isConfigured,
                                    spotifyConnected = profile.spotifyConnected || vm.spotifyManager.isConnected,
                                    isSyncingSpotify = isSyncingSpotify,
                                    weeklyRecapState = weeklyRecapState,
                                    currentTrackTitle = playback.currentTrack?.title.orEmpty(),
                                    currentTrackArtist = playback.currentTrack?.artist.orEmpty(),
                                    isGuest = isGuest,
                                    onSelectTemplate = vm::setTemplate,
                                    onSelectSkin = vm::setPlayerSkin,
                                    onUpdateVisualTweaks = vm::updateVisualTweaks,
                                    onConnectSpotify = {
                                        vm.spotifyManager.startOAuthFlow()
                                            .onFailure { vm.emitToast(it.message ?: "Spotify setup needed", true) }
                                    },
                                    onSyncSpotify = vm::syncSpotifyLibrary,
                                    onDisconnectSpotify = vm::disconnectSpotify,
                                    onSaveSocialIntegrations = vm::updateSocialIntegrations,
                                    onImportPlaylistText = vm::importPlaylistFromText,
                                    onGenerateWeeklyRecap = vm::generateWeeklyRecap,
                                    onUpgradeFromGuest = triggerGoogleUpgrade,
                                    onSignOut = {
                                        if (isGuest) onSignedOut()
                                        else signOutUser(credentialManager, scope, onSignedOut)
                                    }
                                )
                            }
                        }

                        if (useRail && !isPlayerExpanded && playback.currentTrack != null) {
                            MiniPlayerBar(
                                state = playback,
                                onExpand = { isPlayerExpanded = true },
                                onTogglePlay = vm.playbackController::togglePlayPause,
                                onNext = { vm.playbackController.playNext() },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                                    .padding(bottom = 8.dp)
                            )
                        }
                    }
                }
            }
            }

            // Fullscreen Expandable Now Playing Studio (6 Player Skins)
            AnimatedVisibility(
                visible = isPlayerExpanded && playback.currentTrack != null,
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(tween(240)) + scaleIn(initialScale = 0.94f, animationSpec = tween(300)),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = tween(260, easing = FastOutSlowInEasing)
                ) + fadeOut(tween(200))
            ) {
                BackHandler { isPlayerExpanded = false }
                val cur = playback.currentTrack
                val isFav = cur != null && cloudTracks.any {
                    (it.streamOrUri == cur.streamOrUri || (it.externalId.isNotBlank() && it.externalId == cur.externalId)) && it.favorite
                }
                NowPlayingScreen(
                    state = playback,
                    activeSkin = PlayerSkinId.fromRaw(profile.playerSkinId),
                    lyricsState = lyricsStatus,
                    aiTranslationState = aiTranslationState,
                    isFavorite = isFav,
                    onSelectSkin = vm::setPlayerSkin,
                    onDismiss = { isPlayerExpanded = false },
                    onTogglePlay = vm.playbackController::togglePlayPause,
                    onNext = { vm.playbackController.playNext() },
                    onPrevious = vm.playbackController::playPrevious,
                    onSeek = vm.playbackController::seekTo,
                    onToggleShuffle = vm.playbackController::toggleShuffle,
                    onCycleRepeat = vm.playbackController::cycleRepeatMode,
                    onToggleFavorite = vm::toggleFavorite,
                    onTranslateLyrics = vm::translateCurrentLyrics,
                    onSetSleepTimer = vm.playbackController::startSleepTimer,
                    onPlayQueueTrack = vm::playTrack,
                    onToast = vm::emitToast
                )
            }
        }
    }
}
