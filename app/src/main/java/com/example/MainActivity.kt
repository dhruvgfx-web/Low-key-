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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.model.AuraTemplateId
import com.example.model.PlayerSkinId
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

private data class NavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val LOWKEY_TABS = listOf(
    NavTab("Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    NavTab("Search", Icons.Rounded.Search, Icons.Outlined.Search, "nav_discover"),
    NavTab("Library", Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic, "nav_library"),
    NavTab("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_studio")
)

class MainActivity : ComponentActivity() {
    private val pendingSpotifyUri = MutableStateFlow<android.net.Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure App Check with launch intent before setContent, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        captureSpotifyRedirect(intent)

        setContent {
            LowkeyAppRoot(
                spotifyCallbackFlow = pendingSpotifyUri,
                onConsumeCallback = { pendingSpotifyUri.value = null }
            )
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
private fun LowkeyAppRoot(
    spotifyCallbackFlow: StateFlow<android.net.Uri?>,
    onConsumeCallback: () -> Unit
) {
    // Open straight into Lowkey (Mochy-style zero login wall).
    // When signed out, run strictly in isolated local Guest Mode (zero Firestore reads/writes).
    var currentUser by remember {
        mutableStateOf(runCatching { Firebase.auth.currentUser }.getOrNull())
    }

    DisposableEffect(Unit) {
        val auth = runCatching { Firebase.auth }.getOrNull()
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth?.addAuthStateListener(listener)
        onDispose { auth?.removeAuthStateListener(listener) }
    }

    val activeKey = if (currentUser != null) "user:${currentUser!!.uid}" else "guest_local"

    Crossfade(
        targetState = activeKey,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "root_session_transition"
    ) { target ->
        val isGuest = target == "guest_local"
        val uid = if (isGuest) "guest_local" else target.removePrefix("user:")
        key(target) {
            LowkeyShell(
                userId = uid,
                isGuest = isGuest,
                spotifyCallbackFlow = spotifyCallbackFlow,
                onConsumeCallback = onConsumeCallback,
                onSignedOut = { currentUser = null },
                onGoogleAuthCompleted = {
                    currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LowkeyShell(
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
    val tasteSnapshot by vm.tasteSnapshot.collectAsStateWithLifecycle()
    val moreLikeTracks by vm.moreLikeTracks.collectAsStateWithLifecycle()
    val toast by vm.toast.collectAsStateWithLifecycle()
    val callbackUri by spotifyCallbackFlow.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var isPlayerExpanded by rememberSaveable { mutableStateOf(false) }
    var isAudioLabOpen by rememberSaveable { mutableStateOf(false) }
    var pendingPlaylistTrack by remember { mutableStateOf<com.example.model.CloudTrack?>(null) }
    var quickPlaylistName by remember { mutableStateOf("") }

    val favoriteKeys = remember(cloudTracks) {
        buildSet {
            cloudTracks.forEach { t ->
                if (t.favorite) {
                    if (t.streamOrUri.isNotBlank()) add(t.streamOrUri)
                    if (t.externalId.isNotBlank()) add(t.externalId)
                }
            }
        }
    }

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
        cornerRadiusDp = profile.cornerRadiusDp.toInt().coerceIn(8, 24),
        blurIntensity = profile.blurIntensity.toFloat().coerceIn(0f, 1f),
        glowEnabled = profile.glowEnabled,
        lyricScale = profile.lyricScale.toFloat().coerceIn(0.8f, 1.5f)
    )

    val triggerGoogleSignIn: () -> Unit = {
        val cm = credentialManager
        if (cm == null) {
            vm.emitToast("Google Sign-In unavailable here — local mode active", true)
        } else {
            onGoogleSignInClicked(
                context = context,
                credentialManager = cm,
                scope = scope,
                onAuthSuccess = onGoogleAuthCompleted,
                onAuthError = { msg -> vm.emitToast(msg, true) },
                onAuthCancelled = {}
            )
        }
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
                                    .background(Color.Transparent)
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                                    .padding(bottom = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AnimatedVisibility(
                                    visible = playback.currentTrack != null,
                                    enter = slideInVertically(
                                        initialOffsetY = { it },
                                        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
                                    ) + fadeIn(tween(180)),
                                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(150))
                                ) {
                                    MiniPlayerBar(
                                        state = playback,
                                        onExpand = { isPlayerExpanded = true },
                                        onTogglePlay = vm.playbackController::togglePlayPause,
                                        onNext = { vm.playbackController.playNext() },
                                        onPrevious = { vm.playbackController.playPrevious() }
                                    )
                                }
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp),
                                    shape = CircleShape,
                                    color = palette.surface.copy(alpha = if (palette.isDark) 0.94f else 0.96f),
                                    border = BorderStroke(
                                        width = 0.8.dp,
                                        color = if (palette.isDark) Color.White.copy(alpha = 0.12f) else palette.borderColor
                                    ),
                                    shadowElevation = 4.dp
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(62.dp)
                                            .padding(horizontal = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        LOWKEY_TABS.forEachIndexed { idx, tab ->
                                            val selected = selectedTab == idx && !isAudioLabOpen
                                            val tint by animateColorAsState(
                                                targetValue = if (selected) palette.onBackground else palette.mutedText,
                                                animationSpec = tween(180),
                                                label = "nav_tint_$idx"
                                            )
                                            val pillBg by animateColorAsState(
                                                targetValue = if (selected) {
                                                    if (palette.isDark) Color.White.copy(alpha = 0.13f) else palette.onBackground.copy(alpha = 0.09f)
                                                } else Color.Transparent,
                                                animationSpec = tween(200),
                                                label = "nav_pill_$idx"
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .padding(horizontal = 2.dp)
                                                    .clip(CircleShape)
                                                    .background(pillBg)
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null,
                                                        onClick = {
                                                            isAudioLabOpen = false
                                                            selectedTab = idx
                                                        }
                                                    )
                                                    .testTag(tab.testTag),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tab.label,
                                                        tint = tint,
                                                        modifier = Modifier.size(21.dp)
                                                    )
                                                    Text(
                                                        text = tab.label,
                                                        fontSize = 10.sp,
                                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                        color = tint,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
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
                                containerColor = palette.background.copy(alpha = 0.94f),
                                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                            ) {
                                LOWKEY_TABS.forEachIndexed { idx, tab ->
                                    val selected = selectedTab == idx && !isAudioLabOpen
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            isAudioLabOpen = false
                                            selectedTab = idx
                                        },
                                        icon = {
                                            Icon(
                                                if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            if (isAudioLabOpen) {
                                BackHandler { isAudioLabOpen = false }
                                AudioLabScreen(
                                    currentPreset = playback.audioPreset,
                                    sleepTimerRemainingSec = playback.sleepTimerRemainingSec,
                                    audioSessionId = playback.audioSessionId,
                                    onApplyPresetLive = vm.playbackController::updateAudioPreset,
                                    onSavePresetCloud = vm::saveAudioPreset,
                                    onSetSleepTimer = vm.playbackController::startSleepTimer,
                                    onBack = { isAudioLabOpen = false }
                                )
                            } else {
                                AnimatedContent(
                                    targetState = selectedTab,
                                    transitionSpec = {
                                        fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                                    },
                                    label = "main_tab_fade"
                                ) { tab ->
                                    when (tab) {
                                        0 -> HomeScreen(
                                            profile = profile,
                                            playback = playback,
                                            selectedGenre = selectedGenre,
                                            trendingState = trendingState,
                                            cloudTracks = cloudTracks,
                                            isGuest = isGuest,
                                            onSelectGenre = vm::loadTrending,
                                            onPlayTrack = vm::playTrack,
                                            onToggleFavorite = vm::toggleFavorite,
                                            onOpenSearch = { selectedTab = 1 },
                                            onOpenAudioLab = { isAudioLabOpen = true },
                                            onOpenSettings = { selectedTab = 3 },
                                            onRetryTrending = { vm.loadTrending(selectedGenre) },
                                            onSignIn = triggerGoogleSignIn,
                                            favoriteKeys = favoriteKeys,
                                            onAddToPlaylist = { pendingPlaylistTrack = it },
                                            tasteSnapshot = tasteSnapshot,
                                            moreLikeTracks = moreLikeTracks,
                                            onStartSmartRadio = { artist ->
                                                vm.startSmartRadio(seedArtist = artist, seedTrack = playback.currentTrack)
                                            }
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
                                            onToggleFavorite = vm::toggleFavorite,
                                            favoriteKeys = favoriteKeys,
                                            onAddToPlaylist = { pendingPlaylistTrack = it }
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
                                            onDeletePlaylist = vm::deletePlaylist,
                                            onAddToPlaylist = { pendingPlaylistTrack = it }
                                        )
                                        3 -> StudioScreen(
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
                                            onOpenAudioLab = { isAudioLabOpen = true },
                                            onConnectSpotify = {
                                                vm.spotifyManager.startOAuthFlow()
                                                    .onFailure { vm.emitToast(it.message ?: "Spotify setup needed", true) }
                                            },
                                            onSyncSpotify = vm::syncSpotifyLibrary,
                                            onDisconnectSpotify = vm::disconnectSpotify,
                                            onSaveSocialIntegrations = vm::updateSocialIntegrations,
                                            onSyncListenBrainz = vm::importFromListenBrainz,
                                            onImportPlaylistText = vm::importPlaylistFromText,
                                            onGenerateWeeklyRecap = vm::generateWeeklyRecap,
                                            onUpgradeFromGuest = triggerGoogleSignIn,
                                            onSignOut = {
                                                val cm = credentialManager
                                                if (cm == null) {
                                                    runCatching { Firebase.auth.signOut() }
                                                    onSignedOut()
                                                } else {
                                                    signOutUser(cm, scope, onSignedOut)
                                                }
                                            },
                                            tasteSnapshot = tasteSnapshot,
                                            onToggleAutoRadio = vm::setAutoRadioEnabled,
                                            onStartSmartRadio = { artist ->
                                                vm.startSmartRadio(seedArtist = artist, seedTrack = playback.currentTrack)
                                            },
                                            onResetTaste = vm::resetTasteProfile
                                        )
                                    }
                                }
                            }

                            if (useRail && !isPlayerExpanded && playback.currentTrack != null) {
                                MiniPlayerBar(
                                    state = playback,
                                    onExpand = { isPlayerExpanded = true },
                                    onTogglePlay = vm.playbackController::togglePlayPause,
                                    onNext = { vm.playbackController.playNext() },
                                    onPrevious = { vm.playbackController.playPrevious() },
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

            // Fullscreen Mochy-Style Now Playing Sheet
            AnimatedVisibility(
                visible = isPlayerExpanded && playback.currentTrack != null,
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(tween(200)),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                ) + fadeOut(tween(160))
            ) {
                BackHandler { isPlayerExpanded = false }
                val cur = playback.currentTrack
                val isFav = cur != null && (
                    cur.streamOrUri in favoriteKeys ||
                        (cur.externalId.isNotBlank() && cur.externalId in favoriteKeys)
                    )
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
                    onOpenAudioLab = {
                        isPlayerExpanded = false
                        isAudioLabOpen = true
                    },
                    onPlayQueueTrack = vm::playTrack,
                    onRemoveFromQueue = vm.playbackController::removeFromQueue,
                    onClearUpcomingQueue = vm.playbackController::clearUpcomingQueue,
                    onAddToPlaylist = { pendingPlaylistTrack = it },
                    favoriteKeys = favoriteKeys,
                    onBeginScratch = vm.playbackController::beginVinylScratch,
                    onUpdateScratch = vm.playbackController::updateVinylScratch,
                    onEndScratch = vm.playbackController::endVinylScratch,
                    onTonearmLift = vm.playbackController::pauseForTonearmLift,
                    onTonearmDrop = vm.playbackController::dropTonearmAt,
                    onVinylRpmChanged = vm.playbackController::setVinylRpmMultiplier,
                    onToast = vm::emitToast
                )
            }

            pendingPlaylistTrack?.let { trackToAdd ->
                ModalBottomSheet(
                    onDismissRequest = { pendingPlaylistTrack = null },
                    containerColor = palette.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Add to playlist",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.onSurface
                        )
                        Text(
                            text = "${trackToAdd.title} • ${trackToAdd.artist}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.mutedText,
                            maxLines = 1
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = quickPlaylistName,
                                onValueChange = { quickPlaylistName = it },
                                placeholder = { Text("New playlist name") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    if (quickPlaylistName.isNotBlank()) {
                                        vm.createPlaylist(quickPlaylistName.trim(), "Created from Lowkey")
                                        quickPlaylistName = ""
                                    }
                                },
                                enabled = quickPlaylistName.isNotBlank()
                            ) {
                                Icon(Icons.Rounded.Add, "Create", modifier = Modifier.size(18.dp))
                            }
                        }
                        if (playlists.isEmpty()) {
                            Text(
                                text = "Create your first playlist above to start saving tracks.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.mutedText
                            )
                        } else {
                            playlists.take(8).forEach { pl ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = palette.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            vm.addTrackToPlaylist(pl, trackToAdd)
                                            pendingPlaylistTrack = null
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null, tint = palette.primary)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pl.name, style = MaterialTheme.typography.titleMedium, color = palette.onSurface)
                                            Text("${pl.trackIds.size} songs", style = MaterialTheme.typography.labelSmall, color = palette.mutedText)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
