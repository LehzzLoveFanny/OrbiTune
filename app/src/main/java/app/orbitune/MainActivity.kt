package app.orbitune

import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.orbitune.data.model.AmbientSoundscapeState
import app.orbitune.data.model.AppIconVariant
import app.orbitune.data.model.AppThemeMode
import app.orbitune.data.model.AudioPlaybackConfig
import app.orbitune.data.model.AudioQuality
import app.orbitune.data.model.LyricsState
import app.orbitune.data.model.NowPlayingConfig
import app.orbitune.data.model.RecapUiState
import app.orbitune.data.model.Track
import app.orbitune.data.model.UserAccountState
import app.orbitune.data.model.WakeAlarmConfig
import app.orbitune.overlay.IslandConfig
import app.orbitune.i18n.AppLanguage
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import app.orbitune.playback.WakeAlarmReceiver
import app.orbitune.ui.components.AddToPlaylistDialog
import app.orbitune.ui.components.AmbientMixerBottomSheet
import app.orbitune.ui.components.AudioEffectsBottomSheet
import app.orbitune.ui.components.BpmMetronomeDialog
import app.orbitune.ui.components.DrivingModeOverlay
import app.orbitune.ui.components.EditTrackTagDialog
import app.orbitune.ui.components.EqualizerBottomSheet
import app.orbitune.ui.components.FloatingHotbar
import app.orbitune.ui.components.MainTab
import app.orbitune.ui.components.MiniPlayerBar
import app.orbitune.ui.components.MusicQuizDialog
import app.orbitune.ui.components.NowPlayingCustomizerBottomSheet
import app.orbitune.ui.components.OrbiTuneEntryLoadingScreen
import app.orbitune.ui.components.PlaylistNameDialog
import app.orbitune.ui.components.QueueBottomSheet
import app.orbitune.ui.components.ShareLyricCardDialog
import app.orbitune.ui.components.ShareStudioMode
import app.orbitune.ui.components.SleepTimerBottomSheet
import app.orbitune.ui.components.TrackQuickActionSheet
import app.orbitune.ui.components.WakeAlarmDialog
import app.orbitune.ui.components.shareTrack
import java.util.Locale
import app.orbitune.ui.screens.account.AccountScreen
import app.orbitune.ui.screens.account.RecapScreen
import app.orbitune.ui.screens.auth.YouTubeLoginScreen
import app.orbitune.ui.screens.detail.AlbumDetailScreen
import app.orbitune.ui.screens.detail.ArtistDetailScreen
import app.orbitune.ui.screens.detail.BrowseDetailScreen
import app.orbitune.ui.screens.detail.LocalPlaylistDetailScreen
import app.orbitune.ui.screens.detail.PlaylistDetailScreen
import app.orbitune.ui.screens.home.HomeScreen
import app.orbitune.ui.screens.library.LibraryScreen
import app.orbitune.ui.screens.onboarding.OnboardingScreen
import app.orbitune.ui.screens.player.FullLyricsScreen
import app.orbitune.ui.screens.player.LockScreenLyricsActivity
import app.orbitune.ui.screens.player.NowPlayingScreen
import app.orbitune.ui.screens.search.SearchScreen
import app.orbitune.ui.screens.settings.BackupSettingsScreen
import app.orbitune.ui.screens.settings.DynamicIslandSettingsScreen
import app.orbitune.ui.screens.settings.LanguageSettingsScreen
import app.orbitune.ui.screens.settings.LyricsSettingsScreen
import app.orbitune.ui.screens.settings.QualitySettingsScreen
import app.orbitune.ui.screens.settings.SettingsScreen
import app.orbitune.ui.screens.settings.ViewSettingsScreen
import app.orbitune.ui.theme.LocalOrbiTuneColors
import app.orbitune.ui.theme.OrbiTuneTheme
import app.orbitune.ui.theme.themeColorsFor
import com.maxrave.kotlinytmusicscraper.YouTube
import com.maxrave.kotlinytmusicscraper.models.AlbumItem
import com.maxrave.kotlinytmusicscraper.models.ArtistItem
import com.maxrave.kotlinytmusicscraper.models.BrowseEndpoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable data object RouteHome
@Serializable data object RouteSearch
@Serializable data object RouteLibrary
@Serializable data object RouteAccount
@Serializable data object RouteRecap
@Serializable data object RouteSettings
@Serializable data object RouteSettingsView
@Serializable data object RouteSettingsLyrics
@Serializable data object RouteSettingsDynamicIsland
@Serializable data object RouteSettingsQuality
@Serializable data object RouteSettingsLanguage
@Serializable data object RouteSettingsBackup
@Serializable data class RouteAlbum(val browseId: String)
@Serializable data class RouteArtist(val browseId: String)
@Serializable data class RoutePlaylist(val playlistId: String)
@Serializable data class RouteBrowse(val browseId: String, val params: String? = null)
@Serializable data class RouteLocalPlaylist(val playlistId: Long)
@Serializable data object RouteYouTubeLogin

class MainActivity : ComponentActivity() {
    private var volumeKeyHandledByLongPress = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleWakeAlarmIntent(intent)
        setContent {
            val app = application as OrbiTuneApp
            val themeMode by app.prefs.themeMode.collectAsStateWithLifecycle(initialValue = AppThemeMode.WHITE)
            val nowPlayingConfig by app.prefs.nowPlayingConfig.collectAsStateWithLifecycle(initialValue = NowPlayingConfig())
            val appLanguage by app.currentLanguage.collectAsStateWithLifecycle()
            val strings by app.currentStrings.collectAsStateWithLifecycle()

            LaunchedEffect(themeMode, nowPlayingConfig.themeAccentMode) {
                val palette = themeColorsFor(themeMode, nowPlayingConfig.themeAccentMode)
                val transparent = Color.Transparent.toArgb()
                enableEdgeToEdge(
                    statusBarStyle = if (palette.isLight) {
                        SystemBarStyle.light(transparent, transparent)
                    } else {
                        SystemBarStyle.dark(transparent)
                    },
                    navigationBarStyle = if (palette.isLight) {
                        SystemBarStyle.light(transparent, transparent)
                    } else {
                        SystemBarStyle.dark(transparent)
                    },
                )
            }

            OrbiTuneTheme(
                themeMode = themeMode,
                themeAccentMode = nowPlayingConfig.themeAccentMode,
            ) {
                CompositionLocalProvider(LocalAppStrings provides strings) {
                    OrbiTuneRoot(
                        app = app,
                        themeMode = themeMode,
                        appLanguage = appLanguage,
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWakeAlarmIntent(intent)
    }

    private fun handleWakeAlarmIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(WakeAlarmReceiver.EXTRA_WAKE_ALARM_TRIGGERED, false) == true) {
            intent.removeExtra(WakeAlarmReceiver.EXTRA_WAKE_ALARM_TRIGGERED)
            val fadeSec = intent.getIntExtra(WakeAlarmReceiver.EXTRA_WAKE_FADE_SEC, 30)
            val app = application as? OrbiTuneApp
            if (app != null && app.isInitialized) {
                app.playbackManager.startGentleWakePlayback(fadeSec)
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val app = application as? OrbiTuneApp
        val pState = if (app != null && app.isInitialized) app.playbackManager.playerState.value else null
        if (pState != null &&
            (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) &&
            pState.volumeKeySkipEnabled && pState.isPlaying
        ) {
            if (event?.repeatCount == 0) {
                volumeKeyHandledByLongPress = false
                event.startTracking()
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyLongPress(keyCode: Int, event: KeyEvent?): Boolean {
        val app = application as? OrbiTuneApp
        val pState = if (app != null && app.isInitialized) app.playbackManager.playerState.value else null
        if (pState != null && pState.volumeKeySkipEnabled && pState.isPlaying) {
            when (keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    volumeKeyHandledByLongPress = true
                    app!!.playbackManager.skipNext()
                    return true
                }
                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    volumeKeyHandledByLongPress = true
                    app!!.playbackManager.skipPrevious()
                    return true
                }
            }
        }
        return super.onKeyLongPress(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        val app = application as? OrbiTuneApp
        val pState = if (app != null && app.isInitialized) app.playbackManager.playerState.value else null
        if (pState != null &&
            (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) &&
            pState.volumeKeySkipEnabled && pState.isPlaying
        ) {
            if (!volumeKeyHandledByLongPress) {
                val audio = getSystemService(AUDIO_SERVICE) as? AudioManager
                val dir = if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                    AudioManager.ADJUST_RAISE
                } else {
                    AudioManager.ADJUST_LOWER
                }
                audio?.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI)
            }
            volumeKeyHandledByLongPress = false
            return true
        }
        return super.onKeyUp(keyCode, event)
    }
}

@Composable
private fun OrbiTuneRoot(
    app: OrbiTuneApp,
    themeMode: AppThemeMode,
    appLanguage: AppLanguage,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    val onboardingCompleted by app.prefs.onboardingCompleted.collectAsStateWithLifecycle(initialValue = null)
    val appIconVariant by app.prefs.appIconVariant.collectAsStateWithLifecycle(initialValue = AppIconVariant.DEFAULT)
    val audioQuality by app.prefs.audioQuality.collectAsStateWithLifecycle(initialValue = AudioQuality.HIGH)
    val audioPlaybackConfig by app.prefs.audioPlaybackConfig.collectAsStateWithLifecycle(initialValue = AudioPlaybackConfig())
    val accountState by app.prefs.accountState.collectAsStateWithLifecycle(initialValue = UserAccountState())
    val dynamicIslandConfig by app.prefs.islandConfig.collectAsStateWithLifecycle(initialValue = IslandConfig())
    val nowPlayingConfig by app.prefs.nowPlayingConfig.collectAsStateWithLifecycle(initialValue = NowPlayingConfig())

    val playerState by app.playbackManager.playerState.collectAsStateWithLifecycle()
    val lyricsState by app.playbackManager.lyricsState.collectAsStateWithLifecycle()
    val sleepTimerState by app.playbackManager.sleepTimerState.collectAsStateWithLifecycle()
    val downloads by app.playbackManager.downloads.collectAsStateWithLifecycle()
    val activeDownloads by app.playbackManager.activeDownloads.collectAsStateWithLifecycle()
    val spectrumBands by app.spectrumAudioProcessor.spectrumFlow.collectAsStateWithLifecycle()
    val eqState by app.audioEffects.state.collectAsStateWithLifecycle()
    val currentAudioRoute by app.audioEffects.currentAudioRoute.collectAsStateWithLifecycle()
    val trackTagOverrides by app.playbackManager.trackTagOverrides.collectAsStateWithLifecycle()
    val ambientSoundscape by app.prefs.ambientSoundscapeState.collectAsStateWithLifecycle(initialValue = AmbientSoundscapeState())
    val wakeAlarmConfig by app.prefs.wakeAlarmConfig.collectAsStateWithLifecycle(initialValue = WakeAlarmConfig())

    val favorites by app.libraryRepository.favorites.collectAsStateWithLifecycle(initialValue = emptyList())
    val history by app.libraryRepository.history.collectAsStateWithLifecycle(initialValue = emptyList())
    val playlists by app.libraryRepository.playlists.collectAsStateWithLifecycle(initialValue = emptyList())
    val followedArtists by app.libraryRepository.followedArtists.collectAsStateWithLifecycle(initialValue = emptyList())
    val searchHistory by app.libraryRepository.searchHistory.collectAsStateWithLifecycle(initialValue = emptyList())
    val listeningRecap by app.libraryRepository.listeningRecap.collectAsStateWithLifecycle(initialValue = RecapUiState())

    val currentTrackId = playerState.currentTrack?.id
    val currentMoments by remember(currentTrackId) {
        if (currentTrackId != null) app.libraryRepository.observeSongMoments(currentTrackId)
        else flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val downloadedIds = remember(downloads) { downloads.mapTo(HashSet()) { it.videoId } }
    val favoriteIds = remember(favorites) { favorites.mapTo(HashSet()) { it.id } }

    var showOnboardingLoginWebView by rememberSaveable { mutableStateOf(false) }
    var showEntryLoading by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(onboardingCompleted) {
        if (onboardingCompleted != null && showEntryLoading) {
            delay(1350L)
            showEntryLoading = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        when (onboardingCompleted) {
            null -> Unit
            false -> {
                if (showOnboardingLoginWebView) {
                    YouTubeLoginScreen(
                        ytManager = app.ytManager,
                        prefs = app.prefs,
                        onLoginSuccess = {
                            scope.launch { app.prefs.setOnboardingCompleted(true) }
                            showOnboardingLoginWebView = false
                        },
                        onCancel = { showOnboardingLoginWebView = false },
                    )
                } else {
                    OnboardingScreen(
                        onContinueAsGuest = {
                            scope.launch { app.prefs.setOnboardingCompleted(true) }
                        },
                        onLoginWithYouTubeMusic = {
                            showOnboardingLoginWebView = true
                        },
                    )
                }
            }
            true -> {
                OrbiTuneMainAppContent(
                    app = app,
                    themeMode = themeMode,
                    appIconVariant = appIconVariant,
                    appLanguage = appLanguage,
                    audioQuality = audioQuality,
                    audioPlaybackConfig = audioPlaybackConfig,
                    accountState = accountState,
                    dynamicIslandConfig = dynamicIslandConfig,
                    nowPlayingConfig = nowPlayingConfig,
                    playerState = playerState,
                    lyricsState = lyricsState,
                    sleepTimerState = sleepTimerState,
                    downloads = downloads,
                    activeDownloads = activeDownloads,
                    spectrumBands = spectrumBands,
                    eqState = eqState,
                    currentAudioRoute = currentAudioRoute,
                    trackTagOverrides = trackTagOverrides,
                    ambientSoundscape = ambientSoundscape,
                    wakeAlarmConfig = wakeAlarmConfig,
                    favorites = favorites,
                    history = history,
                    playlists = playlists,
                    followedArtists = followedArtists,
                    searchHistory = searchHistory,
                    listeningRecap = listeningRecap,
                    currentMoments = currentMoments,
                    downloadedIds = downloadedIds,
                    favoriteIds = favoriteIds,
                )
            }
        }

        AnimatedVisibility(
            visible = showEntryLoading,
            enter = EnterTransition.None,
            exit = fadeOut(animationSpec = tween(durationMillis = 420)),
        ) {
            OrbiTuneEntryLoadingScreen()
        }
    }
}

@Composable
private fun OrbiTuneMainAppContent(
    app: OrbiTuneApp,
    themeMode: AppThemeMode,
    appIconVariant: AppIconVariant,
    appLanguage: AppLanguage,
    audioQuality: AudioQuality,
    audioPlaybackConfig: AudioPlaybackConfig,
    accountState: UserAccountState,
    dynamicIslandConfig: IslandConfig,
    nowPlayingConfig: NowPlayingConfig,
    playerState: app.orbitune.playback.PlayerUiState,
    lyricsState: LyricsState,
    sleepTimerState: app.orbitune.data.model.SleepTimerState,
    downloads: List<com.lehzz.unduh.DownloadedSong>,
    activeDownloads: Map<String, app.orbitune.data.model.DownloadTaskState>,
    spectrumBands: List<Float>,
    eqState: app.orbitune.data.model.EqualizerState,
    currentAudioRoute: app.orbitune.data.model.AudioRouteType,
    trackTagOverrides: Map<String, app.orbitune.data.model.TrackTagOverride>,
    ambientSoundscape: AmbientSoundscapeState,
    wakeAlarmConfig: WakeAlarmConfig,
    favorites: List<Track>,
    history: List<Track>,
    playlists: List<app.orbitune.data.model.PlaylistUi>,
    followedArtists: List<app.orbitune.data.model.FollowedArtist>,
    searchHistory: List<String>,
    listeningRecap: RecapUiState,
    currentMoments: List<app.orbitune.data.model.SongMoment>,
    downloadedIds: Set<String>,
    favoriteIds: Set<String>,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route.orEmpty()

    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var showFullLyrics by rememberSaveable { mutableStateOf(false) }
    var showDrivingMode by rememberSaveable { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showAudioEffectsSheet by remember { mutableStateOf(false) }
    var showAmbientMixerSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showPlayerCustomizerSheet by remember { mutableStateOf(false) }
    var showShareLyricCard by remember { mutableStateOf(false) }
    var shareTargetTrack by remember { mutableStateOf<Track?>(null) }
    var shareStudioInitialMode by remember { mutableStateOf(ShareStudioMode.SONG_CARD_IPHONE) }
    var shareSelectedLineIndices by remember { mutableStateOf<List<Int>>(emptyList()) }
    var showBpmMetronomeDialog by remember { mutableStateOf(false) }
    var showMusicQuizDialog by remember { mutableStateOf(false) }
    var showWakeAlarmDialog by remember { mutableStateOf(false) }
    var quickActionTrack by remember { mutableStateOf<Track?>(null) }
    var editingTagTrack by remember { mutableStateOf<Track?>(null) }
    var playlistTargetTrack by remember { mutableStateOf<Track?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var renamePlaylistTarget by remember { mutableStateOf<Pair<Long, String>?>(null) }

    val selectedTab = when {
        currentRoute.contains("RouteSearch") -> MainTab.SEARCH
        currentRoute.contains("RouteLibrary") || currentRoute.contains("RouteLocalPlaylist") -> MainTab.LIBRARY
        currentRoute.contains("RouteAccount") || currentRoute.contains("RouteSettings") || currentRoute.contains("RouteRecap") -> MainTab.ACCOUNT
        else -> MainTab.HOME
    }

    val hideBottomChrome = currentRoute.contains("RouteYouTubeLogin")
    val hasMiniPlayer = playerState.currentTrack != null
    val bottomContentPadding = if (hasMiniPlayer) 184.dp else 108.dp

    fun navigateToTab(tab: MainTab) {
        val dest: Any = when (tab) {
            MainTab.HOME -> RouteHome
            MainTab.SEARCH -> RouteSearch
            MainTab.LIBRARY -> RouteLibrary
            MainTab.ACCOUNT -> RouteAccount
        }
        navController.navigate(dest) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openArtistForTrack(track: Track) {
        val directId = track.artistId
        if (!directId.isNullOrBlank()) {
            showNowPlaying = false
            navController.navigate(RouteArtist(directId))
            return
        }
        scope.launch {
            val found = app.ytManager.search(track.artist, YouTube.SearchFilter.FILTER_ARTIST)
                .getOrNull()?.items?.firstOrNull() as? ArtistItem
            if (found != null) {
                showNowPlaying = false
                navController.navigate(RouteArtist(found.id))
            } else {
                Toast.makeText(app, s.artistNotFound, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun openAlbumForTrack(track: Track) {
        val directId = track.albumId
        if (!directId.isNullOrBlank()) {
            showNowPlaying = false
            navController.navigate(RouteAlbum(directId))
            return
        }
        val query = track.album?.takeIf { it.isNotBlank() } ?: track.title
        scope.launch {
            val found = app.ytManager.search(query, YouTube.SearchFilter.FILTER_ALBUM)
                .getOrNull()?.items?.firstOrNull() as? AlbumItem
            if (found != null) {
                showNowPlaying = false
                navController.navigate(RouteAlbum(found.browseId))
            } else {
                Toast.makeText(app, s.albumNotFound, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun toggleFavoriteTrack(track: Track) {
        scope.launch {
            val likedNow = app.libraryRepository.toggleFavorite(track)
            if (!track.isLocal && accountState.isLoggedIn) {
                app.ytManager.setLiked(track.id, likedNow)
            }
        }
    }

    fun runDuplicateCleanup() {
        scope.launch {
            val removed = app.libraryRepository.cleanupDuplicates()
            val msg = if (removed > 0) formatLocalized(s.duplicatesCleanedFmt, removed) else s.noDuplicatesFoundToast
            Toast.makeText(app, msg, Toast.LENGTH_SHORT).show()
        }
    }

    val openQuickActions: (Track) -> Unit = { track ->
        quickActionTrack = app.playbackManager.resolveTrackWithOverride(track)
    }
    val pausedSessionTrack = playerState.currentTrack?.takeIf { !playerState.isPlaying && playerState.positionMs > 0L }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(
                        if (!hideBottomChrome && !currentRoute.contains("RouteAlbum") &&
                            !currentRoute.contains("RouteArtist") &&
                            !currentRoute.contains("RoutePlaylist") &&
                            !currentRoute.contains("RouteBrowse") &&
                            !currentRoute.contains("RouteLocalPlaylist")
                        ) {
                            Modifier.windowInsetsPadding(WindowInsets.statusBars)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                NavHost(
                    navController = navController,
                    startDestination = RouteHome,
                    modifier = Modifier.fillMaxSize(),
                ) {
                        composable<RouteHome> {
                            HomeScreen(
                                ytManager = app.ytManager,
                                recentHistory = history,
                                bottomContentPadding = bottomContentPadding,
                                onPlayTrack = { app.playbackManager.playTrack(it) },
                                onPlayQueue = { tracks, idx -> app.playbackManager.playQueue(tracks, idx) },
                                onOpenAlbum = { navController.navigate(RouteAlbum(it)) },
                                onOpenArtist = { navController.navigate(RouteArtist(it)) },
                                onOpenPlaylist = { navController.navigate(RoutePlaylist(it)) },
                                onOpenBrowse = { ep -> navController.navigate(RouteBrowse(ep.browseId, ep.params)) },
                                pausedTrack = pausedSessionTrack,
                                pausedPositionMs = playerState.positionMs,
                                onResumeSession = { app.playbackManager.togglePlayPause() },
                                onLongClickTrack = openQuickActions,
                                appIconVariant = appIconVariant,
                            )
                        }

                        composable<RouteSearch> {
                            SearchScreen(
                                ytManager = app.ytManager,
                                libraryRepository = app.libraryRepository,
                                searchHistory = searchHistory,
                                currentTrackId = playerState.currentTrack?.id,
                                downloadedIds = downloadedIds,
                                activeDownloads = activeDownloads,
                                bottomContentPadding = bottomContentPadding,
                                onPlayTrack = { app.playbackManager.playTrack(it) },
                                onPlayNext = { app.playbackManager.playNext(it) },
                                onAddToQueue = { app.playbackManager.addToQueue(it) },
                                onDownload = { app.playbackManager.downloadTrack(it) },
                                onDeleteDownload = { app.playbackManager.deleteDownload(it) },
                                onAddToPlaylist = { playlistTargetTrack = it },
                                onOpenAlbum = { navController.navigate(RouteAlbum(it)) },
                                onOpenArtist = { navController.navigate(RouteArtist(it)) },
                                onOpenPlaylist = { navController.navigate(RoutePlaylist(it)) },
                                onLongClickTrack = openQuickActions,
                            )
                        }

                        composable<RouteLibrary> {
                            LibraryScreen(
                                ytManager = app.ytManager,
                                localAudioRepository = app.localAudioRepository,
                                musicDownloader = app.musicDownloader,
                                accountState = accountState,
                                favorites = favorites,
                                history = history,
                                playlists = playlists,
                                downloads = downloads,
                                activeDownloads = activeDownloads,
                                currentTrackId = playerState.currentTrack?.id,
                                bottomContentPadding = bottomContentPadding,
                                onPlayQueue = { tracks, idx -> app.playbackManager.playQueue(tracks, idx) },
                                onPlayNext = { app.playbackManager.playNext(it) },
                                onAddToQueue = { app.playbackManager.addToQueue(it) },
                                onDownload = { app.playbackManager.downloadTrack(it) },
                                onCancelDownload = { app.playbackManager.cancelDownload(it) },
                                onDeleteDownload = { app.playbackManager.deleteDownload(it) },
                                onAddToPlaylist = { playlistTargetTrack = it },
                                onCreatePlaylist = { showCreatePlaylistDialog = true },
                                onDeletePlaylist = { id -> scope.launch { app.libraryRepository.deletePlaylist(id) } },
                                onOpenLocalPlaylist = { id -> navController.navigate(RouteLocalPlaylist(id)) },
                                onOpenYtPlaylist = { id -> navController.navigate(RoutePlaylist(id)) },
                                onClearHistory = { scope.launch { app.libraryRepository.clearHistory() } },
                                onOpenArtist = { navController.navigate(RouteArtist(it)) },
                                onOpenAlbum = { navController.navigate(RouteAlbum(it)) },
                                onLongClickTrack = openQuickActions,
                                onCleanupDuplicates = ::runDuplicateCleanup,
                                followedArtists = followedArtists,
                                onUnfollowArtist = { id -> scope.launch { app.libraryRepository.unfollowArtist(id) } },
                            )
                        }

                        composable<RouteAccount> {
                            AccountScreen(
                                prefs = app.prefs,
                                accountState = accountState,
                                appLanguage = appLanguage,
                                eqState = eqState,
                                sleepTimerState = sleepTimerState,
                                recapState = listeningRecap,
                                bottomContentPadding = bottomContentPadding,
                                onOpenRecap = { navController.navigate(RouteRecap) },
                                onOpenSettings = { navController.navigate(RouteSettings) },
                                onOpenYouTubeLogin = { navController.navigate(RouteYouTubeLogin) },
                                onOpenEqualizer = { showEqualizerSheet = true },
                                onOpenSleepTimer = { showSleepTimerSheet = true },
                                onOpenAmbientMixer = { showAmbientMixerSheet = true },
                                onOpenMusicQuiz = { showMusicQuizDialog = true },
                                onOpenWakeAlarm = { showWakeAlarmDialog = true },
                            )
                        }

                        composable<RouteRecap> {
                            RecapScreen(
                                recap = listeningRecap,
                                bottomContentPadding = bottomContentPadding,
                                onPlayTrack = { track -> app.playbackManager.playTrack(track) },
                                onResetStats = { scope.launch { app.libraryRepository.clearListeningStats() } },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable<RouteSettings> {
                            SettingsScreen(
                                themeMode = themeMode,
                                appIconVariant = appIconVariant,
                                audioQuality = audioQuality,
                                dynamicIslandConfig = dynamicIslandConfig,
                                appLanguage = appLanguage,
                                favoritesCount = favorites.size,
                                historyCount = history.size,
                                playlistsCount = playlists.size,
                                bottomContentPadding = bottomContentPadding,
                                onBack = { navController.popBackStack() },
                                onOpenView = { navController.navigate(RouteSettingsView) },
                                onOpenLyrics = { navController.navigate(RouteSettingsLyrics) },
                                onOpenDynamicIsland = { navController.navigate(RouteSettingsDynamicIsland) },
                                onOpenQuality = { navController.navigate(RouteSettingsQuality) },
                                onOpenLanguage = { navController.navigate(RouteSettingsLanguage) },
                                onOpenBackup = { navController.navigate(RouteSettingsBackup) },
                            )
                        }

                        composable<RouteSettingsView> {
                            ViewSettingsScreen(
                                prefs = app.prefs,
                                themeMode = themeMode,
                                appIconVariant = appIconVariant,
                                nowPlayingConfig = nowPlayingConfig,
                                bottomContentPadding = bottomContentPadding,
                                onOpenLyricsSettings = { navController.navigate(RouteSettingsLyrics) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable<RouteSettingsLyrics> {
                            LyricsSettingsScreen(
                                prefs = app.prefs,
                                nowPlayingConfig = nowPlayingConfig,
                                bottomContentPadding = bottomContentPadding,
                                onBack = { navController.popBackStack() },
                                onOpenLockScreenMode = { openLockScreenLyricsPreview(app) },
                            )
                        }

                        composable<RouteSettingsDynamicIsland> {
                            DynamicIslandSettingsScreen(
                                prefs = app.prefs,
                                islandConfig = dynamicIslandConfig,
                                playerState = playerState,
                                lyricsState = lyricsState,
                                bottomContentPadding = bottomContentPadding,
                                onTogglePlayPause = { app.playbackManager.togglePlayPause() },
                                onSkipNext = { app.playbackManager.skipNext() },
                                onSkipPrevious = { app.playbackManager.skipPrevious() },
                                onSeekTo = { app.playbackManager.seekTo(it) },
                                onBack = { navController.popBackStack() },
                                favoriteIds = favoriteIds,
                                onToggleFavorite = { app.playbackManager.toggleCurrentFavorite() },
                                spectrumBands = spectrumBands,
                                onOpenFloatingLyricsSettings = { navController.navigate(RouteSettingsLyrics) },
                            )
                        }

                        composable<RouteSettingsQuality> {
                            QualitySettingsScreen(
                                prefs = app.prefs,
                                audioPlaybackConfig = audioPlaybackConfig,
                                eqState = eqState,
                                sleepTimerState = sleepTimerState,
                                bottomContentPadding = bottomContentPadding,
                                onOpenEqualizer = { showEqualizerSheet = true },
                                onOpenSleepTimer = { showSleepTimerSheet = true },
                                onBack = { navController.popBackStack() },
                                onOpenAudioEffects = { showAudioEffectsSheet = true },
                                onOpenBpmMetronome = { showBpmMetronomeDialog = true },
                                onOpenWakeAlarm = { showWakeAlarmDialog = true },
                            )
                        }

                        composable<RouteSettingsLanguage> {
                            LanguageSettingsScreen(
                                prefs = app.prefs,
                                currentLanguage = appLanguage,
                                bottomContentPadding = bottomContentPadding,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable<RouteSettingsBackup> {
                            BackupSettingsScreen(
                                backupManager = app.backupManager,
                                favoritesCount = favorites.size,
                                historyCount = history.size,
                                playlistsCount = playlists.size,
                                bottomContentPadding = bottomContentPadding,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable<RouteAlbum> { entry ->
                            val route = entry.toRoute<RouteAlbum>()
                            AlbumDetailScreen(
                                browseId = route.browseId,
                                ytManager = app.ytManager,
                                currentTrackId = playerState.currentTrack?.id,
                                downloadedIds = downloadedIds,
                                activeDownloads = activeDownloads,
                                bottomContentPadding = bottomContentPadding,
                                onBack = { navController.popBackStack() },
                                onPlayQueue = { tracks, idx -> app.playbackManager.playQueue(tracks, idx) },
                                onPlayNext = { app.playbackManager.playNext(it) },
                                onAddToQueue = { app.playbackManager.addToQueue(it) },
                                onDownload = { app.playbackManager.downloadTrack(it) },
                                onDeleteDownload = { app.playbackManager.deleteDownload(it) },
                                onAddToPlaylist = { playlistTargetTrack = it },
                                onOpenAlbum = { navController.navigate(RouteAlbum(it)) },
                                onOpenArtist = { navController.navigate(RouteArtist(it)) },
                                onLongClickTrack = openQuickActions,
                            )
                        }

                        composable<RouteArtist> { entry ->
                            val route = entry.toRoute<RouteArtist>()
                            ArtistDetailScreen(
                                browseId = route.browseId,
                                ytManager = app.ytManager,
                                accountState = accountState,
                                currentTrackId = playerState.currentTrack?.id,
                                downloadedIds = downloadedIds,
                                activeDownloads = activeDownloads,
                                bottomContentPadding = bottomContentPadding,
                                onBack = { navController.popBackStack() },
                                onPlayQueue = { tracks, idx -> app.playbackManager.playQueue(tracks, idx) },
                                onPlayNext = { app.playbackManager.playNext(it) },
                                onAddToQueue = { app.playbackManager.addToQueue(it) },
                                onDownload = { app.playbackManager.downloadTrack(it) },
                                onDeleteDownload = { app.playbackManager.deleteDownload(it) },
                                onAddToPlaylist = { playlistTargetTrack = it },
                                onOpenAlbum = { navController.navigate(RouteAlbum(it)) },
                                onOpenArtist = { navController.navigate(RouteArtist(it)) },
                                onOpenPlaylist = { navController.navigate(RoutePlaylist(it)) },
                                onOpenBrowse = { ep -> navController.navigate(RouteBrowse(ep.browseId, ep.params)) },
                                onLongClickTrack = openQuickActions,
                                libraryRepository = app.libraryRepository,
                            )
                        }

                        composable<RoutePlaylist> { entry ->
                            val route = entry.toRoute<RoutePlaylist>()
                            PlaylistDetailScreen(
                                playlistId = route.playlistId,
                                ytManager = app.ytManager,
                                currentTrackId = playerState.currentTrack?.id,
                                downloadedIds = downloadedIds,
                                activeDownloads = activeDownloads,
                                bottomContentPadding = bottomContentPadding,
                                onBack = { navController.popBackStack() },
                                onPlayQueue = { tracks, idx -> app.playbackManager.playQueue(tracks, idx) },
                                onPlayNext = { app.playbackManager.playNext(it) },
                                onAddToQueue = { app.playbackManager.addToQueue(it) },
                                onDownload = { app.playbackManager.downloadTrack(it) },
                                onDeleteDownload = { app.playbackManager.deleteDownload(it) },
                                onAddToPlaylist = { playlistTargetTrack = it },
                                onOpenAlbum = { navController.navigate(RouteAlbum(it)) },
                                onOpenArtist = { navController.navigate(RouteArtist(it)) },
                                onLongClickTrack = openQuickActions,
                            )
                        }

                        composable<RouteBrowse> { entry ->
                            val route = entry.toRoute<RouteBrowse>()
                            BrowseDetailScreen(
                                endpoint = BrowseEndpoint(browseId = route.browseId, params = route.params),
                                ytManager = app.ytManager,
                                currentTrackId = playerState.currentTrack?.id,
                                downloadedIds = downloadedIds,
                                activeDownloads = activeDownloads,
                                bottomContentPadding = bottomContentPadding,
                                onBack = { navController.popBackStack() },
                                onPlayQueue = { tracks, idx -> app.playbackManager.playQueue(tracks, idx) },
                                onPlayNext = { app.playbackManager.playNext(it) },
                                onAddToQueue = { app.playbackManager.addToQueue(it) },
                                onDownload = { app.playbackManager.downloadTrack(it) },
                                onDeleteDownload = { app.playbackManager.deleteDownload(it) },
                                onAddToPlaylist = { playlistTargetTrack = it },
                                onOpenAlbum = { navController.navigate(RouteAlbum(it)) },
                                onOpenArtist = { navController.navigate(RouteArtist(it)) },
                                onOpenPlaylist = { navController.navigate(RoutePlaylist(it)) },
                                onOpenBrowse = { ep -> navController.navigate(RouteBrowse(ep.browseId, ep.params)) },
                                onLongClickTrack = openQuickActions,
                            )
                        }

                        composable<RouteLocalPlaylist> { entry ->
                            val route = entry.toRoute<RouteLocalPlaylist>()
                            LocalPlaylistDetailScreen(
                                playlistId = route.playlistId,
                                libraryRepository = app.libraryRepository,
                                currentTrackId = playerState.currentTrack?.id,
                                downloadedIds = downloadedIds,
                                activeDownloads = activeDownloads,
                                bottomContentPadding = bottomContentPadding,
                                onBack = { navController.popBackStack() },
                                onPlayQueue = { tracks, idx -> app.playbackManager.playQueue(tracks, idx) },
                                onPlayNext = { app.playbackManager.playNext(it) },
                                onAddToQueue = { app.playbackManager.addToQueue(it) },
                                onDownload = { app.playbackManager.downloadTrack(it) },
                                onDeleteDownload = { app.playbackManager.deleteDownload(it) },
                                onRequestRename = { id, cur -> renamePlaylistTarget = id to cur },
                                onOpenArtist = { navController.navigate(RouteArtist(it)) },
                                onOpenAlbum = { navController.navigate(RouteAlbum(it)) },
                                onLongClickTrack = openQuickActions,
                            )
                        }

                        composable<RouteYouTubeLogin> {
                            YouTubeLoginScreen(
                                ytManager = app.ytManager,
                                prefs = app.prefs,
                                onLoginSuccess = { navController.popBackStack() },
                                onCancel = { navController.popBackStack() },
                            )
                        }
                }
            }
        }

        // Bottom Floating Mini Player + iOS 26 Hotbar
        if (!hideBottomChrome && !showNowPlaying && !showFullLyrics && !showDrivingMode) {
            Column(
                modifier = Modifier.align(Alignment.BottomCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                playerState.currentTrack?.let { current ->
                    val upcomingQueue = remember(playerState.queue, playerState.currentIndex) {
                        if (playerState.currentIndex >= 0 && playerState.queue.size > playerState.currentIndex + 1) {
                            (playerState.currentIndex + 1 until playerState.queue.size).map { idx ->
                                idx to playerState.queue[idx]
                            }
                        } else {
                            emptyList()
                        }
                    }
                    MiniPlayerBar(
                        track = current,
                        isPlaying = playerState.isPlaying,
                        isBuffering = playerState.isBuffering,
                        positionMs = playerState.positionMs,
                        durationMs = playerState.durationMs,
                        onTogglePlayPause = { app.playbackManager.togglePlayPause() },
                        onOpenNowPlaying = { showNowPlaying = true },
                        onSkipNext = { app.playbackManager.skipNext() },
                        onSkipPrevious = { app.playbackManager.skipPrevious() },
                        onSwipeUp = { showNowPlaying = true },
                        upcomingQueue = upcomingQueue,
                        onJumpToQueueIndex = { idx -> app.playbackManager.jumpToQueueIndex(idx) },
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                FloatingHotbar(
                    selectedTab = selectedTab,
                    onSelectTab = ::navigateToTab,
                )
            }
        }

        // Now Playing Full Screen Overlay
        AnimatedVisibility(
            visible = showNowPlaying && playerState.currentTrack != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            val currentId = playerState.currentTrack?.id
            NowPlayingScreen(
                playerState = playerState,
                lyricsState = lyricsState,
                nowPlayingConfig = nowPlayingConfig,
                spectrumBands = spectrumBands,
                sleepTimerActive = sleepTimerState.isActive,
                isFavorite = currentId != null && currentId in favoriteIds,
                isDownloaded = currentId != null && currentId in downloadedIds,
                onClose = { showNowPlaying = false },
                onTogglePlayPause = { app.playbackManager.togglePlayPause() },
                onSkipNext = { app.playbackManager.skipNext() },
                onSkipPrevious = { app.playbackManager.skipPrevious() },
                onSeekTo = { app.playbackManager.seekTo(it) },
                onToggleShuffle = { app.playbackManager.toggleShuffle() },
                onCycleRepeat = { app.playbackManager.cycleRepeat() },
                onToggleFavorite = ::toggleFavoriteTrack,
                onOpenFullLyrics = { showFullLyrics = true },
                onOpenQueue = { showQueueSheet = true },
                onOpenCustomizer = { showPlayerCustomizerSheet = true },
                onOpenLyricsSettings = {
                    showNowPlaying = false
                    navController.navigate(RouteSettingsLyrics)
                },
                onOpenShareLyricCard = {
                    shareTargetTrack = playerState.currentTrack
                    shareStudioInitialMode = ShareStudioMode.LYRIC_CARD
                    shareSelectedLineIndices = emptyList()
                    showShareLyricCard = true
                },
                onDownloadTrack = { app.playbackManager.downloadTrack(it) },
                onDeleteDownload = { app.playbackManager.deleteDownload(it) },
                onAddToPlaylist = { playlistTargetTrack = it },
                onPlayNext = {
                    app.playbackManager.playNext(it)
                    Toast.makeText(app, s.addedToPlayNextToast, Toast.LENGTH_SHORT).show()
                },
                onViewArtist = ::openArtistForTrack,
                onViewAlbum = ::openAlbumForTrack,
                onOpenSleepTimer = { showSleepTimerSheet = true },
                onOpenEqualizer = { showEqualizerSheet = true },
                onOpenAudioEffects = { showAudioEffectsSheet = true },
                onOpenDrivingMode = { showDrivingMode = true },
                onToggleAbLoop = { app.playbackManager.toggleAbLoopPoint() },
                onOpenLockScreenMode = { openLockScreenLyricsPreview(app) },
                moments = currentMoments,
                onAddMoment = {
                    app.playbackManager.addMomentAtCurrentPosition()
                    Toast.makeText(app, s.momentsSavedToast, Toast.LENGTH_SHORT).show()
                },
                onDeleteMoment = { momentId -> app.playbackManager.deleteSongMoment(momentId) },
                nextTrack = app.playbackManager.peekNextTrackPublic(),
                onOpenShareSongCard = {
                    shareTargetTrack = playerState.currentTrack
                    shareStudioInitialMode = ShareStudioMode.SONG_CARD_IPHONE
                    shareSelectedLineIndices = emptyList()
                    showShareLyricCard = true
                },
            )
        }

        // Full Synced Lyrics Overlay
        AnimatedVisibility(
            visible = showFullLyrics && playerState.currentTrack != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            FullLyricsScreen(
                playerState = playerState,
                lyricsState = lyricsState,
                nowPlayingConfig = nowPlayingConfig,
                spectrumBands = spectrumBands,
                sleepTimerActive = sleepTimerState.isActive,
                onSeekTo = { app.playbackManager.seekTo(it) },
                onTogglePlayPause = { app.playbackManager.togglePlayPause() },
                onSkipNext = { app.playbackManager.skipNext() },
                onSkipPrevious = { app.playbackManager.skipPrevious() },
                onToggleShuffle = { app.playbackManager.toggleShuffle() },
                onCycleRepeat = { app.playbackManager.cycleRepeat() },
                onUpdateConfig = { updated ->
                    scope.launch { app.prefs.updateNowPlayingConfig(updated) }
                },
                onOpenCustomizer = { showPlayerCustomizerSheet = true },
                onOpenLyricsSettings = {
                    showFullLyrics = false
                    showNowPlaying = false
                    navController.navigate(RouteSettingsLyrics)
                },
                onOpenQueue = { showQueueSheet = true },
                onOpenSleepTimer = { showSleepTimerSheet = true },
                onOpenShareLyricCard = {
                    shareTargetTrack = playerState.currentTrack
                    shareStudioInitialMode = ShareStudioMode.LYRIC_CARD
                    shareSelectedLineIndices = emptyList()
                    showShareLyricCard = true
                },
                onClose = { showFullLyrics = false },
                onOpenShareSongCard = {
                    shareTargetTrack = playerState.currentTrack
                    shareStudioInitialMode = ShareStudioMode.SONG_CARD_IPHONE
                    shareSelectedLineIndices = emptyList()
                    showShareLyricCard = true
                },
                onSavePerTrackOffset = { offsetMs ->
                    playerState.currentTrack?.id?.let { tid ->
                        app.playbackManager.savePerTrackLyricOffset(tid, offsetMs)
                    }
                },
                onSearchManualLyrics = { qTitle, qArtist ->
                    app.playbackManager.searchManualLyrics(qTitle, qArtist)
                },
                onOpenAudioEffects = { showAudioEffectsSheet = true },
                onOpenDrivingMode = { showDrivingMode = true },
                onOpenLockScreenMode = { openLockScreenLyricsPreview(app) },
                onToggleVocalReducer = { app.playbackManager.setVocalReducerEnabled(!playerState.vocalReducerEnabled) },
                onOpenShareLyricCardWithLines = { lines ->
                    shareTargetTrack = playerState.currentTrack
                    shareStudioInitialMode = ShareStudioMode.LYRIC_CARD
                    shareSelectedLineIndices = lines
                    showShareLyricCard = true
                },
            )
        }

        // High-Contrast Gesture / Driving Mode Overlay
        AnimatedVisibility(
            visible = showDrivingMode && playerState.currentTrack != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            val currentTrack = playerState.currentTrack
            DrivingModeOverlay(
                playerState = playerState,
                lyricsState = lyricsState,
                isFavorite = currentTrack != null && currentTrack.id in favoriteIds,
                onTogglePlayPause = { app.playbackManager.togglePlayPause() },
                onSkipNext = { app.playbackManager.skipNext() },
                onSkipPrevious = { app.playbackManager.skipPrevious() },
                onToggleFavorite = { currentTrack?.let(::toggleFavoriteTrack) },
                onToggleAbLoop = { app.playbackManager.toggleAbLoopPoint() },
                onClose = { showDrivingMode = false },
            )
        }
    }

    // Bottom Sheets & Dialogs
    if (showQueueSheet) {
        QueueBottomSheet(
            queue = playerState.queue,
            currentIndex = playerState.currentIndex,
            onJumpTo = { app.playbackManager.jumpToQueueIndex(it) },
            onMoveItem = { from, to -> app.playbackManager.moveQueueItem(from, to) },
            onRemoveItem = { app.playbackManager.removeQueueItem(it) },
            onDismiss = { showQueueSheet = false },
            smartAutoplayEnabled = audioPlaybackConfig.smartAutoplayEnabled,
            onToggleSmartAutoplay = { app.playbackManager.setSmartAutoplayEnabled(it) },
            onVibeMatchQueue = { app.playbackManager.reorderQueueByVibeMatch() },
            onClearPlayedQueue = { app.playbackManager.clearPlayedFromQueue() },
        )
    }

    if (showAudioEffectsSheet) {
        AudioEffectsBottomSheet(
            playerState = playerState,
            audioConfig = audioPlaybackConfig,
            onApplyPreset = { app.playbackManager.applyEffectPreset(it) },
            onSetSpeedAndPitch = { spd, ptc -> app.playbackManager.setSpeedAndPitch(spd, ptc) },
            onSetReverbEnabled = { app.playbackManager.setReverbEnabled(it) },
            onSetSpatial8dEnabled = { app.playbackManager.setSpatial8dEnabled(it) },
            onSetSmartAutoplayEnabled = { app.playbackManager.setSmartAutoplayEnabled(it) },
            onToggleAbLoop = { app.playbackManager.toggleAbLoopPoint() },
            onClearAbLoop = { app.playbackManager.clearAbLoop() },
            onDismiss = { showAudioEffectsSheet = false },
            onSetVocalReducerEnabled = { app.playbackManager.setVocalReducerEnabled(it) },
            onSetSkipSilenceEnabled = { app.playbackManager.setSkipSilenceEnabled(it) },
            onSetLoudnessLimiterEnabled = { app.playbackManager.setLoudnessLimiterEnabled(it) },
            onOpenAmbientMixer = {
                showAudioEffectsSheet = false
                showAmbientMixerSheet = true
            },
            onOpenBpmMetronome = {
                showAudioEffectsSheet = false
                showBpmMetronomeDialog = true
            },
        )
    }

    if (showAmbientMixerSheet) {
        AmbientMixerBottomSheet(
            state = ambientSoundscape,
            onUpdate = { next ->
                scope.launch { app.prefs.saveAmbientSoundscape(next) }
            },
            onDismiss = { showAmbientMixerSheet = false },
        )
    }

    if (showEqualizerSheet) {
        EqualizerBottomSheet(
            eqState = eqState,
            onToggleEnabled = { app.audioEffects.setEnabled(it) },
            onSetBandLevel = { b, lvl -> app.audioEffects.setBandLevel(b, lvl) },
            onApplyPreset = { app.audioEffects.applyPreset(it) },
            onSetBassBoost = { app.audioEffects.setBassBoost(it) },
            onSetTrebleBoost = { app.audioEffects.setTrebleBoost(it) },
            onResetFlat = { app.audioEffects.resetFlat() },
            onDismiss = { showEqualizerSheet = false },
            currentAudioRoute = currentAudioRoute,
            autoEqProfileEnabled = audioPlaybackConfig.autoEqProfileEnabled,
            onToggleAutoEqProfile = { enabled ->
                scope.launch {
                    app.prefs.updateAudioPlaybackConfig(audioPlaybackConfig.copy(autoEqProfileEnabled = enabled))
                }
            },
        )
    }

    if (showSleepTimerSheet) {
        SleepTimerBottomSheet(
            state = sleepTimerState,
            onStartTimer = { mins, finish -> app.playbackManager.startSleepTimer(mins, finish) },
            onCancelTimer = { app.playbackManager.cancelSleepTimer() },
            onDismiss = { showSleepTimerSheet = false },
        )
    }

    if (showPlayerCustomizerSheet) {
        NowPlayingCustomizerBottomSheet(
            prefs = app.prefs,
            config = nowPlayingConfig,
            onOpenLyricsSettings = {
                showFullLyrics = false
                showNowPlaying = false
                navController.navigate(RouteSettingsLyrics)
            },
            onDismiss = { showPlayerCustomizerSheet = false },
        )
    }

    if (showShareLyricCard) {
        val target = shareTargetTrack ?: playerState.currentTrack
        target?.let { current ->
            val matchingLyrics = if (current.id == playerState.currentTrack?.id) {
                lyricsState
            } else {
                LyricsState(trackId = current.id)
            }
            ShareLyricCardDialog(
                track = current,
                lyricsState = matchingLyrics,
                paletteColors = playerState.gradientColors,
                onDismiss = {
                    showShareLyricCard = false
                    shareTargetTrack = null
                    shareSelectedLineIndices = emptyList()
                },
                onShowMessage = { msg -> Toast.makeText(app, msg, Toast.LENGTH_SHORT).show() },
                playbackPositionMs = if (current.id == playerState.currentTrack?.id) playerState.positionMs else 60_000L,
                playbackDurationMs = (current.durationSec * 1000L).coerceAtLeast(
                    if (current.id == playerState.currentTrack?.id) playerState.durationMs else 180_000L,
                ),
                initialMode = shareStudioInitialMode,
                initialSelectedIndices = shareSelectedLineIndices,
            )
        }
    }

    if (showBpmMetronomeDialog) {
        BpmMetronomeDialog(onDismiss = { showBpmMetronomeDialog = false })
    }

    if (showMusicQuizDialog) {
        val candidates = remember(favorites, history, playerState.queue) {
            (favorites + history + playerState.queue).distinctBy { it.id }
        }
        MusicQuizDialog(
            candidateTracks = candidates,
            currentTrack = playerState.currentTrack,
            lyricsState = lyricsState,
            onPlayPreviewClip = { app.playbackManager.playTrack(it) },
            onDismiss = { showMusicQuizDialog = false },
        )
    }

    if (showWakeAlarmDialog) {
        WakeAlarmDialog(
            initialConfig = wakeAlarmConfig,
            onSave = { cfg ->
                scope.launch { app.prefs.saveWakeAlarmConfig(cfg) }
                if (cfg.enabled) {
                    WakeAlarmReceiver.scheduleWakeAlarm(app, cfg)
                    val timeLabel = String.format(Locale.US, "%02d:%02d", cfg.hour, cfg.minute)
                    Toast.makeText(
                        app,
                        formatLocalized(s.wakeAlarmScheduledToastFmt, timeLabel),
                        Toast.LENGTH_SHORT,
                    ).show()
                } else {
                    WakeAlarmReceiver.cancelWakeAlarm(app)
                    Toast.makeText(app, s.wakeAlarmCancelledToast, Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { showWakeAlarmDialog = false },
        )
    }

    quickActionTrack?.let { target ->
        TrackQuickActionSheet(
            track = target,
            isFavorite = target.id in favoriteIds,
            isDownloaded = target.id in downloadedIds,
            playlists = playlists,
            hasTagOverride = trackTagOverrides.containsKey(target.id),
            onPlayNext = {
                app.playbackManager.playNext(target)
                Toast.makeText(app, s.addedToPlayNextToast, Toast.LENGTH_SHORT).show()
            },
            onAddToQueue = {
                app.playbackManager.addToQueue(target)
                Toast.makeText(app, s.addedToQueueToast, Toast.LENGTH_SHORT).show()
            },
            onToggleFavorite = { toggleFavoriteTrack(target) },
            onStartSongRadio = {
                app.playbackManager.startSongRadio(target)
                Toast.makeText(app, s.songRadioStartedToast, Toast.LENGTH_SHORT).show()
            },
            onShareSongCard = {
                shareTargetTrack = target
                shareStudioInitialMode = ShareStudioMode.SONG_CARD_IPHONE
                showShareLyricCard = true
            },
            onShareLink = { shareTrack(app, target, s) },
            onDownload = { app.playbackManager.downloadTrack(target) },
            onDeleteDownload = { app.playbackManager.deleteDownload(target.id) },
            onAddToPlaylist = { plId ->
                scope.launch {
                    app.libraryRepository.addTrackToPlaylist(plId, target)
                    Toast.makeText(app, s.savedToPlaylistToast, Toast.LENGTH_SHORT).show()
                }
            },
            onCreateAndAddPlaylist = { name ->
                scope.launch {
                    val newId = app.libraryRepository.createPlaylist(name)
                    app.libraryRepository.addTrackToPlaylist(newId, target)
                    Toast.makeText(app, formatLocalized(s.savedToNamedPlaylistToastFmt, name), Toast.LENGTH_SHORT).show()
                }
            },
            onEditTrackInfo = { editingTagTrack = target },
            onViewArtist = if (target.artist.isNotBlank()) {
                { openArtistForTrack(target) }
            } else {
                null
            },
            onViewAlbum = if (!target.album.isNullOrBlank() || !target.albumId.isNullOrBlank()) {
                { openAlbumForTrack(target) }
            } else {
                null
            },
            onDismiss = { quickActionTrack = null },
        )
    }

    editingTagTrack?.let { tagTarget ->
        EditTrackTagDialog(
            track = tagTarget,
            existingOverride = trackTagOverrides[tagTarget.id],
            onSave = { title, artist, album, customCoverUri ->
                app.playbackManager.saveTrackTagOverride(tagTarget.id, title, artist, album, customCoverUri)
            },
            onReset = {
                app.playbackManager.clearTrackTagOverride(tagTarget.id)
            },
            onDismiss = { editingTagTrack = null },
        )
    }

    playlistTargetTrack?.let { target ->
        AddToPlaylistDialog(
            track = target,
            playlists = playlists,
            onSelectPlaylist = { plId ->
                scope.launch {
                    app.libraryRepository.addTrackToPlaylist(plId, target)
                    Toast.makeText(app, s.savedToPlaylistToast, Toast.LENGTH_SHORT).show()
                }
            },
            onCreateNewPlaylist = { name ->
                scope.launch {
                    val newId = app.libraryRepository.createPlaylist(name)
                    app.libraryRepository.addTrackToPlaylist(newId, target)
                    Toast.makeText(app, formatLocalized(s.savedToNamedPlaylistToastFmt, name), Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { playlistTargetTrack = null },
        )
    }

    if (showCreatePlaylistDialog) {
        PlaylistNameDialog(
            title = s.createNewPlaylistTitle,
            confirmLabel = s.create,
            onConfirm = { name ->
                scope.launch { app.libraryRepository.createPlaylist(name) }
            },
            onDismiss = { showCreatePlaylistDialog = false },
        )
    }

    renamePlaylistTarget?.let { (plId, currentName) ->
        PlaylistNameDialog(
            title = s.renamePlaylistTitle,
            initialValue = currentName,
            confirmLabel = s.save,
            onConfirm = { newName ->
                scope.launch { app.libraryRepository.renamePlaylist(plId, newName) }
            },
            onDismiss = { renamePlaylistTarget = null },
        )
    }
}

private fun openLockScreenLyricsPreview(app: OrbiTuneApp) {
    runCatching {
        app.startActivity(
            Intent(app, LockScreenLyricsActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
        )
    }
}
