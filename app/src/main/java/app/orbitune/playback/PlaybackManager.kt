package app.orbitune.playback

import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.SystemClock
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.palette.graphics.Palette
import app.orbitune.core.LyricsTranslator
import app.orbitune.core.YouTubeClientManager
import app.orbitune.data.db.LibraryRepository
import app.orbitune.data.model.AudioPlaybackConfig
import app.orbitune.data.model.AudioQuality
import app.orbitune.data.model.AudioRouteType
import app.orbitune.data.model.DeviceEqProfile
import app.orbitune.data.model.DownloadTaskState
import app.orbitune.data.model.LyricLineUi
import app.orbitune.data.model.LyricsState
import app.orbitune.data.model.NowPlayingConfig
import app.orbitune.data.model.PlaybackEffectPreset
import app.orbitune.data.model.PlaybackSessionSnapshot
import app.orbitune.data.model.RepeatMode
import app.orbitune.data.model.SleepTimerState
import app.orbitune.data.model.Track
import app.orbitune.data.model.TrackTagOverride
import app.orbitune.data.model.toTrack
import app.orbitune.data.model.toTrackOrNull
import app.orbitune.data.prefs.OrbiTunePreferences
import com.maxrave.kotlinytmusicscraper.YouTube
import app.orbitune.i18n.AppStrings
import app.orbitune.i18n.IndonesianStrings
import app.orbitune.lyrics.OrbiTuneLyricsParser
import app.orbitune.widget.OrbiTuneWidgetProvider
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.lehzz.lyrics.LyricsEngine
import com.lehzz.unduh.DownloadedSong
import com.lehzz.unduh.MusicDownloader
import com.lehzz.unduh.SongRef
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PlayerUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val errorMessage: String? = null,
    val gradientColors: List<Color> = listOf(Color(0xFF1E3A5F), Color(0xFF3E6CA3), Color(0xFF14243B)),
    val abLoopStartMs: Long? = null,
    val abLoopEndMs: Long? = null,
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    val reverbEnabled: Boolean = false,
    val spatial8dEnabled: Boolean = false,
    val effectPreset: PlaybackEffectPreset = PlaybackEffectPreset.NORMAL,
    val smartAutoplayEnabled: Boolean = true,
    val vocalReducerEnabled: Boolean = false,
    val shakeToSkipEnabled: Boolean = false,
    val volumeKeySkipEnabled: Boolean = false,
    val skipSilenceEnabled: Boolean = false,
    val loudnessLimiterEnabled: Boolean = false,
)

class PlaybackManager(
    private val context: Context,
    private val ytManager: YouTubeClientManager,
    private val musicDownloader: MusicDownloader,
    private val libraryRepository: LibraryRepository,
    private val prefs: OrbiTunePreferences,
    val spectrumProcessor: SpectrumAudioProcessor,
    private val stringsProvider: () -> AppStrings = { IndonesianStrings },
    private val audioEffects: OrbiTuneAudioEffects? = null,
) {
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, throwable ->
            _playerState.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = throwable.localizedMessage ?: stringsProvider().errorLoadAudio,
                )
            }
        },
    )

    private var mediaController: MediaController? = null
    private var controllerInitializing = false
    private var playJob: Job? = null
    private var lyricsJob: Job? = null
    private var translateJob: Job? = null
    private var fadeInJob: Job? = null
    private var sleepTimerJob: Job? = null
    private val imageLoader = ImageLoader(context)

    private val _playerState = MutableStateFlow(PlayerUiState())
    val playerState: StateFlow<PlayerUiState> = _playerState.asStateFlow()

    private val _lyricsState = MutableStateFlow(LyricsState())
    val lyricsState: StateFlow<LyricsState> = _lyricsState.asStateFlow()

    private val _sleepTimerState = MutableStateFlow(SleepTimerState())
    val sleepTimerState: StateFlow<SleepTimerState> = _sleepTimerState.asStateFlow()

    private val _downloads = MutableStateFlow<List<DownloadedSong>>(emptyList())
    val downloads: StateFlow<List<DownloadedSong>> = _downloads.asStateFlow()

    private val _activeDownloads = MutableStateFlow<Map<String, DownloadTaskState>>(emptyMap())
    val activeDownloads: StateFlow<Map<String, DownloadTaskState>> = _activeDownloads.asStateFlow()

    private var pendingTrackAfterConnect: Track? = null

    @Volatile
    private var latestNpConfig = NowPlayingConfig()

    @Volatile
    private var latestAudioConfig = AudioPlaybackConfig()

    @Volatile
    private var favoriteIdsCache: Set<String> = emptySet()

    private val _favoriteIds = MutableStateFlow<Set<String>>(emptySet())
    val favoriteIds: StateFlow<Set<String>> = _favoriteIds.asStateFlow()

    @Volatile
    private var trackTagOverridesCache: Map<String, TrackTagOverride> = emptyMap()

    private val _trackTagOverrides = MutableStateFlow<Map<String, TrackTagOverride>>(emptyMap())
    val trackTagOverrides: StateFlow<Map<String, TrackTagOverride>> = _trackTagOverrides.asStateFlow()

    @Volatile
    private var perTrackLyricOffsetsCache: Map<String, Long> = emptyMap()

    private val _perTrackLyricOffsets = MutableStateFlow<Map<String, Long>>(emptyMap())
    val perTrackLyricOffsets: StateFlow<Map<String, Long>> = _perTrackLyricOffsets.asStateFlow()

    private var restoredResumePositionMs: Long = 0L
    private var restoredSessionTrackId: String? = null
    private var lastSessionSavedAtElapsedMs: Long = 0L
    private var activeAudioRouteCache: AudioRouteType = audioEffects?.currentAudioRoute?.value ?: AudioRouteType.SPEAKER

    private var crossfadeTriggeredTrackId: String? = null
    private var preResolveJob: Job? = null
    private var preResolvedForTrackId: String? = null
    private var smartAutoplayJob: Job? = null
    private var smartAutoplayFetchedForId: String? = null
    private var upcomingShuffleIndex: Int? = null
    private val preResolvedUris = ConcurrentHashMap<String, Pair<Uri, Long>>()
    private var lastEndedKey: String? = null
    private var lastEndedAtMs: Long = 0L
    private var lastTickElapsedMs: Long = 0L
    private var pendingListeningSliceMs: Long = 0L
    private var pendingListeningTrack: Track? = null

    init {
        refreshDownloads()
        connectController()
        observeSettingsAndFavorites()
        restoreLastSessionIfEmpty()
        startPositionTicker()
    }

    fun isTrackFavorite(trackId: String): Boolean = trackId in favoriteIdsCache

    fun toggleCurrentFavorite() {
        val track = _playerState.value.currentTrack ?: return
        scope.launch {
            val isNowFav = libraryRepository.toggleFavorite(track)
            if (!track.isLocal && !ytManager.youtube.cookie.isNullOrBlank()) {
                runCatching { ytManager.setLiked(track.id, isNowFav) }
            }
        }
    }

    private fun syncControllerRepeatMode() {
        val exoRepeat = if (shouldUseNativeRepeatOne(_playerState.value, _sleepTimerState.value)) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
        }
        mediaController?.let { mc ->
            if (mc.repeatMode != exoRepeat) {
                mc.repeatMode = exoRepeat
            }
        }
    }

    private fun observeSettingsAndFavorites() {
        scope.launch {
            libraryRepository.favorites.collect { favs ->
                val ids = favs.mapTo(HashSet()) { it.id }
                favoriteIdsCache = ids
                _favoriteIds.value = ids
                OrbiTuneWidgetProvider.requestUpdate(context)
            }
        }
        scope.launch {
            prefs.audioPlaybackConfig.collectLatest { cfg ->
                latestAudioConfig = cfg
                audioEffects?.setNormalizationEnabled(cfg.volumeNormalization)
                audioEffects?.setLoudnessLimiterEnabled(cfg.loudnessLimiterEnabled)
                audioEffects?.setReverbEnabled(cfg.reverbEnabled)
                spectrumProcessor.spatial8dEnabled = cfg.spatial8dEnabled
                spectrumProcessor.vocalReducerEnabled = cfg.vocalReducerEnabled
                val safeSpeed = cfg.playbackSpeed.coerceIn(0.5f, 2.0f)
                val safePitch = cfg.playbackPitch.coerceIn(0.5f, 2.0f)
                mediaController?.setPlaybackParameters(PlaybackParameters(safeSpeed, safePitch))
                _playerState.update {
                    it.copy(
                        playbackSpeed = safeSpeed,
                        playbackPitch = safePitch,
                        reverbEnabled = cfg.reverbEnabled,
                        spatial8dEnabled = cfg.spatial8dEnabled,
                        effectPreset = cfg.effectPreset,
                        smartAutoplayEnabled = cfg.smartAutoplayEnabled,
                        vocalReducerEnabled = cfg.vocalReducerEnabled,
                        shakeToSkipEnabled = cfg.shakeToSkipEnabled,
                        volumeKeySkipEnabled = cfg.volumeKeySkipEnabled,
                        skipSilenceEnabled = cfg.skipSilenceEnabled,
                        loudnessLimiterEnabled = cfg.loudnessLimiterEnabled,
                    )
                }
                if (cfg.crossfadeSec == 0 && !_sleepTimerState.value.isActive) {
                    mediaController?.volume = 1f
                }
            }
        }
        scope.launch {
            prefs.nowPlayingConfig.collectLatest { cfg ->
                val prev = latestNpConfig
                latestNpConfig = cfg
                if (prev.lyricsSyncOffsetMs != cfg.lyricsSyncOffsetMs) {
                    updateActiveLyricIndices(_playerState.value.positionMs)
                }
                if (prev.lyricsTranslationEnabled != cfg.lyricsTranslationEnabled ||
                    prev.lyricsTranslationLang != cfg.lyricsTranslationLang ||
                    prev.lyricsRomanizationEnabled != cfg.lyricsRomanizationEnabled
                ) {
                    applyTranslationsIfEnabled()
                }
            }
        }
        scope.launch {
            prefs.trackTagOverrides.collectLatest { map ->
                trackTagOverridesCache = map
                _trackTagOverrides.value = map
                _playerState.update { st ->
                    val updatedQueue = st.queue.map { resolveTrackWithOverride(it) }
                    val updatedCurrent = st.currentTrack?.let { resolveTrackWithOverride(it) }
                    st.copy(queue = updatedQueue, currentTrack = updatedCurrent)
                }
            }
        }
        scope.launch {
            prefs.perTrackLyricOffsets.collectLatest { offsets ->
                perTrackLyricOffsetsCache = offsets
                _perTrackLyricOffsets.value = offsets
                updateActiveLyricIndices(_playerState.value.positionMs)
            }
        }
        if (audioEffects != null) {
            scope.launch {
                var hasSeenInitialRoute = false
                audioEffects.currentAudioRoute.collectLatest { newRoute ->
                    val prevRoute = activeAudioRouteCache
                    if (!hasSeenInitialRoute) {
                        hasSeenInitialRoute = true
                        activeAudioRouteCache = newRoute
                        return@collectLatest
                    }
                    if (newRoute == prevRoute) return@collectLatest
                    activeAudioRouteCache = newRoute
                    if (latestAudioConfig.autoEqProfileEnabled) {
                        runCatching {
                            val prevSnap = audioEffects.currentEqProfileSnapshot(prevRoute)
                            if (prevSnap.bandLevels.isNotEmpty()) {
                                prefs.saveDeviceEqProfile(prevSnap)
                            }
                            val savedNext = prefs.getDeviceEqProfiles()[newRoute]
                            if (savedNext != null) {
                                audioEffects.applyDeviceEqProfile(savedNext)
                            }
                        }
                    }
                    if (latestAudioConfig.autoPlayOnBluetoothConnect &&
                        newRoute == AudioRouteType.BLUETOOTH &&
                        prevRoute != AudioRouteType.BLUETOOTH &&
                        !_playerState.value.isPlaying &&
                        _playerState.value.currentTrack != null
                    ) {
                        togglePlayPause()
                    }
                }
            }
        }
    }

    private fun restoreLastSessionIfEmpty() {
        scope.launch {
            val snapshot = runCatching { prefs.getLastSessionSnapshot() }.getOrNull() ?: return@launch
            if (snapshot.queue.isEmpty()) return@launch
            if (_playerState.value.currentTrack != null) return@launch
            val safeIdx = snapshot.currentIndex.coerceIn(0, snapshot.queue.lastIndex)
            val resolvedQueue = snapshot.queue.map { resolveTrackWithOverride(it) }
            val current = resolvedQueue[safeIdx]
            val resumePos = snapshot.positionMs.coerceAtLeast(0L)
            restoredSessionTrackId = current.id
            restoredResumePositionMs = resumePos
            _playerState.update {
                it.copy(
                    queue = resolvedQueue,
                    currentIndex = safeIdx,
                    currentTrack = current,
                    isPlaying = false,
                    isBuffering = false,
                    positionMs = resumePos,
                    durationMs = current.durationSec * 1000L,
                    shuffleEnabled = snapshot.shuffleEnabled,
                    repeatMode = snapshot.repeatMode,
                )
            }
            extractArtworkColors(current.thumbnailUrl)
            loadLyricsForTrack(current)
            OrbiTuneWidgetProvider.requestUpdate(context)
        }
    }

    private fun savePlaybackSessionSnapshot(posMs: Long) {
        val st = _playerState.value
        val current = st.currentTrack ?: return
        if (st.queue.isEmpty()) return
        val snapshot = PlaybackSessionSnapshot(
            queue = st.queue.take(100),
            currentIndex = st.currentIndex.coerceIn(0, (st.queue.size - 1).coerceAtLeast(0)),
            positionMs = posMs.coerceAtLeast(0L),
            shuffleEnabled = st.shuffleEnabled,
            repeatMode = st.repeatMode,
            savedAtMs = System.currentTimeMillis(),
        )
        if (current.id == restoredSessionTrackId && posMs > 0L) {
            restoredResumePositionMs = posMs
        }
        scope.launch(Dispatchers.IO) {
            runCatching { prefs.saveLastSessionSnapshot(snapshot) }
        }
    }

    fun resolveTrackWithOverride(track: Track): Track {
        val ov = trackTagOverridesCache[track.id] ?: return track
        return track.copy(
            title = ov.customTitle?.takeIf { it.isNotBlank() } ?: track.title,
            artist = ov.customArtist?.takeIf { it.isNotBlank() } ?: track.artist,
            album = ov.customAlbum?.takeIf { it.isNotBlank() } ?: track.album,
            thumbnailUrl = ov.customArtworkUri?.takeIf { it.isNotBlank() } ?: track.thumbnailUrl,
        )
    }

    fun effectiveLyricsOffsetMs(trackId: String? = _playerState.value.currentTrack?.id): Long {
        val perTrack = trackId?.let { perTrackLyricOffsetsCache[it] }
        return perTrack ?: latestNpConfig.lyricsSyncOffsetMs
    }

    fun saveTrackTagOverride(
        trackId: String,
        title: String?,
        artist: String?,
        album: String?,
        customCoverUri: String?,
    ) {
        scope.launch {
            prefs.saveTrackTagOverride(
                TrackTagOverride(
                    trackId = trackId,
                    customTitle = title?.trim()?.takeIf { it.isNotBlank() },
                    customArtist = artist?.trim()?.takeIf { it.isNotBlank() },
                    customAlbum = album?.trim()?.takeIf { it.isNotBlank() },
                    customArtworkUri = customCoverUri?.trim()?.takeIf { it.isNotBlank() },
                ),
            )
        }
    }

    fun clearTrackTagOverride(trackId: String) {
        scope.launch {
            prefs.saveTrackTagOverride(TrackTagOverride(trackId = trackId))
        }
    }

    fun savePerTrackLyricOffset(trackId: String, offsetMs: Long) {
        scope.launch {
            prefs.savePerTrackLyricOffset(trackId, offsetMs)
        }
    }

    fun startSongRadio(seedTrack: Track) {
        val resolvedSeed = resolveTrackWithOverride(seedTrack)
        _playerState.update {
            it.copy(
                queue = listOf(resolvedSeed),
                currentIndex = 0,
                currentTrack = resolvedSeed,
                errorMessage = null,
            )
        }
        loadAndPlayTrack(resolvedSeed)
        scope.launch {
            val added = if (!resolvedSeed.isLocal) {
                appendSmartAutoplayRadio(resolvedSeed)
            } else {
                0
            }
            if (added == 0) {
                val query = "${resolvedSeed.title} ${resolvedSeed.artist}".trim()
                val res = ytManager.search(query, YouTube.SearchFilter.FILTER_SONG).getOrNull()
                val similar = res?.items.orEmpty()
                    .mapNotNull { it.toTrackOrNull() }
                    .filter { it.id != resolvedSeed.id }
                    .take(18)
                if (similar.isNotEmpty() && _playerState.value.currentTrack?.id == resolvedSeed.id) {
                    _playerState.update { st ->
                        val existingIds = st.queue.mapTo(HashSet()) { it.id }
                        st.copy(queue = st.queue + similar.filterNot { it.id in existingIds })
                    }
                }
            }
        }
    }

    fun refreshDownloads() {
        _downloads.value = musicDownloader.entries().reversed()
    }

    fun isDownloaded(videoId: String): Boolean = musicDownloader.isDownloaded(videoId)

    private fun connectController() {
        if (mediaController != null || controllerInitializing) return
        controllerInitializing = true
        runCatching {
            val token = SessionToken(context, ComponentName(context, OrbiTunePlaybackService::class.java))
            val future = MediaController.Builder(context, token).buildAsync()
            future.addListener(
                {
                    controllerInitializing = false
                    runCatching { future.get() }
                        .onSuccess { controller ->
                            mediaController = controller
                            controller.addListener(playerListener)
                            val safeSpeed = latestAudioConfig.playbackSpeed.coerceIn(0.5f, 2.0f)
                            val safePitch = latestAudioConfig.playbackPitch.coerceIn(0.5f, 2.0f)
                            controller.setPlaybackParameters(PlaybackParameters(safeSpeed, safePitch))
                            pendingTrackAfterConnect?.let { pending ->
                                pendingTrackAfterConnect = null
                                loadAndPlayTrack(pending)
                            }
                        }
                        .onFailure { err ->
                            pendingTrackAfterConnect = null
                            _playerState.update {
                                it.copy(
                                    isBuffering = false,
                                    isPlaying = false,
                                    errorMessage = err.localizedMessage ?: stringsProvider().errorPlayAudio,
                                )
                            }
                        }
                },
                ContextCompat.getMainExecutor(context),
            )
        }.onFailure { err ->
            controllerInitializing = false
            pendingTrackAfterConnect = null
            _playerState.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = err.localizedMessage ?: stringsProvider().errorPlayAudio,
                )
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _playerState.update { it.copy(isPlaying = isPlaying) }
            if (!isPlaying) {
                spectrumProcessor.clearLevels()
                flushListeningSlice()
                savePlaybackSessionSnapshot(
                    mediaController?.currentPosition?.coerceAtLeast(0L) ?: _playerState.value.positionMs,
                )
            } else {
                lastTickElapsedMs = SystemClock.elapsedRealtime()
            }
            OrbiTuneWidgetProvider.requestUpdate(context)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            val dur = mediaController?.duration?.takeIf { it > 0L } ?: _playerState.value.durationMs
            _playerState.update { it.copy(isBuffering = buffering, durationMs = dur) }
            if (playbackState == Player.STATE_ENDED) {
                handleTrackEnded()
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION) {
                handleNativeAutoLoop(newPosition.positionMs.coerceAtLeast(0L))
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _playerState.value.currentTrack?.id?.let { preResolvedUris.remove(it) }
            _playerState.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = error.localizedMessage ?: stringsProvider().errorPlayAudio,
                )
            }
        }
    }

    fun notifyTrackEndedFromService() {
        handleTrackEnded()
    }

    fun notifyAutoTransitionFromService(newPosMs: Long) {
        handleNativeAutoLoop(newPosMs.coerceAtLeast(0L))
    }

    private fun handleNativeAutoLoop(newPosMs: Long) {
        flushListeningSlice()
        val track = _playerState.value.currentTrack
        _playerState.update { it.copy(positionMs = newPosMs) }
        updateActiveLyricIndices(newPosMs)
        if (track != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    libraryRepository.recordListeningSlice(
                        track = track,
                        deltaMs = 0L,
                        incrementPlay = true,
                    )
                }
            }
        }
    }

    private fun startPositionTicker() {
        lastTickElapsedMs = SystemClock.elapsedRealtime()
        scope.launch {
            while (true) {
                val nowElapsed = SystemClock.elapsedRealtime()
                val delta = (nowElapsed - lastTickElapsedMs).coerceIn(0L, 1000L)
                lastTickElapsedMs = nowElapsed

                val mc = mediaController
                val track = _playerState.value.currentTrack
                if (mc != null && track != null) {
                    val pos = mc.currentPosition.coerceAtLeast(0L)
                    val dur = mc.duration.takeIf { it > 0L }
                        ?: (track.durationSec.toLong() * 1000L)
                    _playerState.update { it.copy(positionMs = pos, durationMs = dur) }
                    updateActiveLyricIndices(pos)

                    if (mc.isPlaying) {
                        if (pendingListeningTrack?.id != track.id) {
                            flushListeningSlice()
                            pendingListeningTrack = track
                        }
                        pendingListeningSliceMs += delta
                        if (pendingListeningSliceMs >= 5_000L) {
                            flushListeningSlice()
                        }
                        if (nowElapsed - lastSessionSavedAtElapsedMs >= 6_000L) {
                            lastSessionSavedAtElapsedMs = nowElapsed
                            savePlaybackSessionSnapshot(pos)
                        }
                    }

                    // Enforce A-B segment loop when both markers are set
                    val stateSnap = _playerState.value
                    val loopA = stateSnap.abLoopStartMs
                    val loopB = stateSnap.abLoopEndMs
                    if (loopA != null && loopB != null && loopB > loopA && mc.isPlaying && pos >= loopB) {
                        mc.seekTo(loopA)
                    }

                    // Prefetch Smart Autoplay Radio tracks near end of final queue item
                    if (mc.isPlaying && dur > 12_000L && (dur - pos) in 1L..10_000L &&
                        !hasNextTrack() && stateSnap.repeatMode == RepeatMode.OFF &&
                        latestAudioConfig.smartAutoplayEnabled && !track.isLocal &&
                        smartAutoplayFetchedForId != track.id
                    ) {
                        smartAutoplayFetchedForId = track.id
                        smartAutoplayJob?.cancel()
                        smartAutoplayJob = scope.launch {
                            appendSmartAutoplayRadio(track)
                        }
                    }

                    // Pre-resolve upcoming track stream URL near track end for minimal transition gap
                    if (mc.isPlaying && dur > 8_000L && (dur - pos) in 1L..6_000L &&
                        !shouldUseNativeRepeatOne(_playerState.value, _sleepTimerState.value)
                    ) {
                        val nextTrack = peekNextTrack()
                        if (nextTrack != null && !nextTrack.isLocal && preResolvedForTrackId != nextTrack.id) {
                            preResolvedForTrackId = nextTrack.id
                            preResolveJob?.cancel()
                            preResolveJob = scope.launch(Dispatchers.IO) {
                                resolvePlayableUri(nextTrack)
                            }
                        }
                    }

                    val sleepSnap = _sleepTimerState.value
                    val isSleepFadeActive = sleepSnap.isActive &&
                        !sleepSnap.finishCurrentSong &&
                        sleepSnap.remainingMillis in 1L..15_000L

                    // Crossfade volume ramp near end of track
                    val crossfadeSec = latestAudioConfig.crossfadeSec
                    if (crossfadeSec > 0 && mc.isPlaying && dur > crossfadeSec * 1000L + 1500L &&
                        _playerState.value.repeatMode != RepeatMode.ONE && hasNextTrack()
                    ) {
                        val crossfadeMs = crossfadeSec * 1000L
                        val remaining = dur - pos
                        if (remaining in 1..crossfadeMs) {
                            val ratio = (remaining.toFloat() / crossfadeMs.toFloat()).coerceIn(0.08f, 1f)
                            mc.volume = ratio
                            if (remaining <= 260L && crossfadeTriggeredTrackId != track.id) {
                                crossfadeTriggeredTrackId = track.id
                                skipNext(fadeIn = true)
                            }
                        } else if (fadeInJob?.isActive != true && !isSleepFadeActive) {
                            mc.volume = 1f
                        }
                    } else if (fadeInJob?.isActive != true && !isSleepFadeActive) {
                        mc.volume = 1f
                    }
                }
                delay(100L)
            }
        }
    }

    private fun flushListeningSlice() {
        val sliceMs = pendingListeningSliceMs
        val track = pendingListeningTrack
        pendingListeningSliceMs = 0L
        if (track != null && sliceMs >= 400L) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    libraryRepository.recordListeningSlice(
                        track = track,
                        deltaMs = sliceMs,
                        incrementPlay = false,
                    )
                }
            }
        }
    }

    fun hasNextTrack(): Boolean {
        val st = _playerState.value
        if (st.queue.isEmpty()) return false
        return when {
            st.repeatMode == RepeatMode.ALL -> true
            st.shuffleEnabled && st.queue.size > 1 -> true
            else -> st.currentIndex in 0 until (st.queue.size - 1)
        }
    }

    fun hasPreviousTrack(): Boolean {
        val st = _playerState.value
        if (st.queue.isEmpty()) return false
        return st.currentIndex > 0 || st.repeatMode == RepeatMode.ALL || st.positionMs > 3000L
    }

    fun playTrack(track: Track, autoFetchUpNext: Boolean = true) {
        _playerState.update {
            it.copy(
                queue = listOf(track),
                currentIndex = 0,
                currentTrack = track,
                errorMessage = null,
            )
        }
        loadAndPlayTrack(track)
        if (autoFetchUpNext && !track.isLocal) {
            scope.launch {
                ytManager.loadUpNext(track.id).onSuccess { next ->
                    val extras = next.items.map { it.toTrack() }.filter { it.id != track.id }
                    if (extras.isNotEmpty() && _playerState.value.currentTrack?.id == track.id) {
                        _playerState.update { state ->
                            val existingIds = state.queue.mapTo(HashSet()) { it.id }
                            val merged = state.queue + extras.filterNot { it.id in existingIds }
                            state.copy(queue = merged)
                        }
                    }
                }
            }
        }
    }

    fun playQueue(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val track = tracks[safeIndex]
        _playerState.update {
            it.copy(
                queue = tracks,
                currentIndex = safeIndex,
                currentTrack = track,
                errorMessage = null,
            )
        }
        loadAndPlayTrack(track)
    }

    fun playNext(track: Track) {
        _playerState.update { st ->
            if (st.queue.isEmpty()) {
                return@update st.copy(queue = listOf(track), currentIndex = 0, currentTrack = track)
            }
            val list = st.queue.toMutableList()
            val insertAt = (st.currentIndex + 1).coerceIn(0, list.size)
            list.add(insertAt, track)
            st.copy(queue = list)
        }
        if (_playerState.value.currentTrack?.id == track.id && _playerState.value.queue.size == 1) {
            loadAndPlayTrack(track)
        }
    }

    fun addToQueue(track: Track) {
        _playerState.update { st ->
            if (st.queue.isEmpty()) {
                st.copy(queue = listOf(track), currentIndex = 0, currentTrack = track)
            } else {
                st.copy(queue = st.queue + track)
            }
        }
        if (_playerState.value.queue.size == 1) {
            loadAndPlayTrack(track)
        }
    }

    fun jumpToQueueIndex(index: Int, fadeIn: Boolean = false) {
        val st = _playerState.value
        if (index !in st.queue.indices) return
        val track = st.queue[index]
        _playerState.update { it.copy(currentIndex = index, currentTrack = track, errorMessage = null) }
        loadAndPlayTrack(track, fadeIn = fadeIn)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        _playerState.update { st ->
            if (fromIndex !in st.queue.indices || toIndex !in st.queue.indices || fromIndex == toIndex) return@update st
            val list = st.queue.toMutableList()
            val currentId = st.currentTrack?.id
            val moved = list.removeAt(fromIndex)
            list.add(toIndex, moved)
            val newCurrentIndex = if (currentId != null) list.indexOfFirst { it.id == currentId } else st.currentIndex
            st.copy(queue = list, currentIndex = newCurrentIndex)
        }
    }

    fun removeQueueItem(index: Int) {
        val st = _playerState.value
        if (index !in st.queue.indices) return
        val list = st.queue.toMutableList()
        val removingCurrent = index == st.currentIndex
        list.removeAt(index)
        if (list.isEmpty()) {
            flushListeningSlice()
            mediaController?.stop()
            _playerState.value = PlayerUiState()
            _lyricsState.value = LyricsState()
            return
        }
        val newIndex = when {
            removingCurrent -> index.coerceAtMost(list.lastIndex)
            index < st.currentIndex -> st.currentIndex - 1
            else -> st.currentIndex
        }
        val nextTrack = list[newIndex]
        _playerState.update {
            it.copy(queue = list, currentIndex = newIndex, currentTrack = nextTrack)
        }
        if (removingCurrent) {
            loadAndPlayTrack(nextTrack)
        }
    }

    fun reorderQueueByVibeMatch() {
        upcomingShuffleIndex = null
        _playerState.update { st ->
            if (st.queue.size <= 2 || st.currentIndex !in st.queue.indices) return@update st
            val head = st.queue.take(st.currentIndex + 1)
            val upcoming = st.queue.drop(st.currentIndex + 1)
            if (upcoming.size <= 1) return@update st
            val matched = computeVibeMatchedUpcoming(st.currentTrack, upcoming)
            st.copy(queue = head + matched)
        }
    }

    fun clearPlayedFromQueue() {
        upcomingShuffleIndex = null
        _playerState.update { st ->
            if (st.currentIndex <= 0 || st.currentIndex !in st.queue.indices) return@update st
            val trimmed = st.queue.drop(st.currentIndex)
            st.copy(queue = trimmed, currentIndex = 0)
        }
    }

    fun getLocalPlayablePathForTrack(track: Track?): String? {
        if (track == null) return null
        if (track.isLocal && !track.localUri.isNullOrBlank()) {
            return track.localUri
        }
        return musicDownloader.downloadedFile(track.id)?.takeIf { it.exists() }?.absolutePath
    }

    fun togglePlayPause() {
        val mc = mediaController ?: run {
            connectController()
            return
        }
        if (mc.isPlaying) {
            mc.pause()
        } else {
            if (mc.playbackState == Player.STATE_IDLE || mc.mediaItemCount == 0) {
                _playerState.value.currentTrack?.let { loadAndPlayTrack(it) }
            } else {
                mc.play()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val target = positionMs.coerceAtLeast(0L)
        mediaController?.seekTo(target)
        _playerState.update { it.copy(positionMs = target) }
        updateActiveLyricIndices(target)
    }

    fun skipNext(fadeIn: Boolean = false) {
        val st = _playerState.value
        if (st.queue.isEmpty()) return
        val nextIndex = computeNextIndex(st) ?: return
        upcomingShuffleIndex = null
        jumpToQueueIndex(nextIndex, fadeIn = fadeIn)
    }

    private fun computeNextIndex(st: PlayerUiState): Int? {
        return when {
            st.shuffleEnabled && st.queue.size > 1 -> {
                val cached = upcomingShuffleIndex?.takeIf { it in st.queue.indices && it != st.currentIndex }
                if (cached != null) {
                    cached
                } else {
                    val candidates = st.queue.indices.filter { it != st.currentIndex }
                    candidates.random().also { upcomingShuffleIndex = it }
                }
            }
            st.currentIndex + 1 < st.queue.size -> st.currentIndex + 1
            st.repeatMode == RepeatMode.ALL -> 0
            else -> null
        }
    }

    private fun peekNextTrack(): Track? {
        val st = _playerState.value
        val idx = computeNextIndex(st) ?: return null
        return st.queue.getOrNull(idx)
    }

    fun peekNextTrackPublic(): Track? = peekNextTrack()

    fun skipPrevious() {
        val mc = mediaController
        if (mc != null && mc.currentPosition > 3500L) {
            seekTo(0L)
            return
        }
        val st = _playerState.value
        if (st.queue.isEmpty()) return
        val prevIndex = when {
            st.currentIndex > 0 -> st.currentIndex - 1
            st.repeatMode == RepeatMode.ALL -> st.queue.lastIndex
            else -> {
                seekTo(0L)
                return
            }
        }
        upcomingShuffleIndex = null
        jumpToQueueIndex(prevIndex)
    }

    fun toggleShuffle() {
        upcomingShuffleIndex = null
        _playerState.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeat() {
        _playerState.update { st ->
            val next = when (st.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            st.copy(repeatMode = next)
        }
        syncControllerRepeatMode()
    }

    private fun handleTrackEnded() {
        val st = _playerState.value
        val trackKey = "${st.currentTrack?.id}_${st.currentIndex}"
        val nowElapsed = SystemClock.elapsedRealtime()
        if (lastEndedKey == trackKey && nowElapsed - lastEndedAtMs < 650L) {
            return
        }
        lastEndedKey = trackKey
        lastEndedAtMs = nowElapsed

        flushListeningSlice()
        if (_sleepTimerState.value.isActive && _sleepTimerState.value.finishCurrentSong) {
            cancelSleepTimer()
            mediaController?.pause()
            return
        }

        if (st.repeatMode == RepeatMode.ONE || (st.repeatMode == RepeatMode.ALL && st.queue.size == 1)) {
            val mc = mediaController
            if (mc != null && mc.mediaItemCount > 0) {
                syncControllerRepeatMode()
                mc.seekTo(0L)
                if (mc.playbackState == Player.STATE_ENDED || mc.playbackState == Player.STATE_IDLE) {
                    mc.prepare()
                }
                mc.play()
                _playerState.update { it.copy(positionMs = 0L, isPlaying = true) }
                updateActiveLyricIndices(0L)
            } else {
                st.currentTrack?.let { loadAndPlayTrack(it) }
            }
            return
        }

        if (hasNextTrack()) {
            skipNext()
        } else if (latestAudioConfig.smartAutoplayEnabled && st.currentTrack != null && !st.currentTrack.isLocal) {
            val endedTrack = st.currentTrack
            scope.launch {
                val added = appendSmartAutoplayRadio(endedTrack)
                if (added > 0 && hasNextTrack()) {
                    skipNext()
                } else {
                    _playerState.update { it.copy(isPlaying = false, positionMs = 0L) }
                }
            }
        } else {
            _playerState.update { it.copy(isPlaying = false, positionMs = 0L) }
        }
    }

    private suspend fun appendSmartAutoplayRadio(seedTrack: Track): Int {
        val result = ytManager.loadUpNext(seedTrack.id).getOrNull() ?: return 0
        val existingIds = _playerState.value.queue.mapTo(HashSet()) { it.id }
        val fresh = result.items.map { it.toTrack() }.filter { it.id !in existingIds && it.id != seedTrack.id }
        if (fresh.isNotEmpty()) {
            _playerState.update { state ->
                val curIds = state.queue.mapTo(HashSet()) { it.id }
                val toAdd = fresh.filterNot { it.id in curIds }
                state.copy(queue = state.queue + toAdd)
            }
        }
        return fresh.size
    }

    fun applyEffectPreset(preset: PlaybackEffectPreset) {
        scope.launch {
            val cur = latestAudioConfig
            val updated = when (preset) {
                PlaybackEffectPreset.NORMAL -> cur.copy(
                    playbackSpeed = 1.0f,
                    playbackPitch = 1.0f,
                    reverbEnabled = false,
                    spatial8dEnabled = false,
                    effectPreset = PlaybackEffectPreset.NORMAL,
                )
                PlaybackEffectPreset.SLOWED_REVERB -> cur.copy(
                    playbackSpeed = 0.85f,
                    playbackPitch = 0.88f,
                    reverbEnabled = true,
                    spatial8dEnabled = false,
                    effectPreset = PlaybackEffectPreset.SLOWED_REVERB,
                )
                PlaybackEffectPreset.NIGHTCORE -> cur.copy(
                    playbackSpeed = 1.25f,
                    playbackPitch = 1.22f,
                    reverbEnabled = false,
                    spatial8dEnabled = false,
                    effectPreset = PlaybackEffectPreset.NIGHTCORE,
                )
                PlaybackEffectPreset.SPATIAL_8D -> cur.copy(
                    playbackSpeed = 1.0f,
                    playbackPitch = 1.0f,
                    reverbEnabled = true,
                    spatial8dEnabled = true,
                    effectPreset = PlaybackEffectPreset.SPATIAL_8D,
                )
                PlaybackEffectPreset.CUSTOM -> cur.copy(effectPreset = PlaybackEffectPreset.CUSTOM)
            }
            prefs.updateAudioPlaybackConfig(updated)
        }
    }

    fun setSpeedAndPitch(speed: Float, pitch: Float) {
        scope.launch {
            val s = speed.coerceIn(0.5f, 2.0f)
            val p = pitch.coerceIn(0.5f, 2.0f)
            prefs.updateAudioPlaybackConfig(
                latestAudioConfig.copy(
                    playbackSpeed = s,
                    playbackPitch = p,
                    effectPreset = PlaybackEffectPreset.CUSTOM,
                ),
            )
        }
    }

    fun setReverbEnabled(enabled: Boolean) {
        scope.launch {
            prefs.updateAudioPlaybackConfig(
                latestAudioConfig.copy(
                    reverbEnabled = enabled,
                    effectPreset = PlaybackEffectPreset.CUSTOM,
                ),
            )
        }
    }

    fun setSpatial8dEnabled(enabled: Boolean) {
        scope.launch {
            prefs.updateAudioPlaybackConfig(
                latestAudioConfig.copy(
                    spatial8dEnabled = enabled,
                    effectPreset = PlaybackEffectPreset.CUSTOM,
                ),
            )
        }
    }

    fun setSmartAutoplayEnabled(enabled: Boolean) {
        scope.launch {
            prefs.updateAudioPlaybackConfig(
                latestAudioConfig.copy(smartAutoplayEnabled = enabled),
            )
        }
    }

    fun setVocalReducerEnabled(enabled: Boolean) {
        scope.launch {
            prefs.updateAudioPlaybackConfig(
                latestAudioConfig.copy(vocalReducerEnabled = enabled),
            )
        }
    }

    fun setShakeToSkipEnabled(enabled: Boolean) {
        scope.launch {
            prefs.updateAudioPlaybackConfig(
                latestAudioConfig.copy(shakeToSkipEnabled = enabled),
            )
        }
    }

    fun setVolumeKeySkipEnabled(enabled: Boolean) {
        scope.launch {
            prefs.updateAudioPlaybackConfig(
                latestAudioConfig.copy(volumeKeySkipEnabled = enabled),
            )
        }
    }

    fun setSkipSilenceEnabled(enabled: Boolean) {
        scope.launch {
            prefs.updateAudioPlaybackConfig(
                latestAudioConfig.copy(skipSilenceEnabled = enabled),
            )
        }
    }

    fun setLoudnessLimiterEnabled(enabled: Boolean) {
        scope.launch {
            prefs.updateAudioPlaybackConfig(
                latestAudioConfig.copy(loudnessLimiterEnabled = enabled),
            )
        }
    }

    fun startGentleWakePlayback(fadeInSec: Int = 30) {
        scope.launch {
            if (_playerState.value.currentTrack == null) {
                val favs = libraryRepository.favorites.first()
                val hist = libraryRepository.history.first()
                val seed = (favs + hist).distinctBy { it.id }
                if (seed.isEmpty()) return@launch
                playQueue(seed, startIndex = 0)
            } else {
                val mc = mediaController
                if (mc == null) {
                    connectController()
                    pendingTrackAfterConnect = _playerState.value.currentTrack
                } else if (!mc.isPlaying) {
                    if (mc.playbackState == Player.STATE_IDLE || mc.mediaItemCount == 0) {
                        _playerState.value.currentTrack?.let { loadAndPlayTrack(it) }
                    } else {
                        mc.play()
                    }
                }
            }
            var waitAttempts = 0
            while (mediaController == null && waitAttempts < 25) {
                delay(120L)
                waitAttempts++
            }
            val mc = mediaController ?: return@launch
            fadeInJob?.cancel()
            val totalMs = (fadeInSec.coerceIn(5, 90) * 1000L)
            fadeInJob = scope.launch {
                val steps = 30
                val stepDelay = (totalMs / steps).coerceAtLeast(100L)
                mc.volume = 0.05f
                if (!mc.isPlaying && mc.mediaItemCount > 0) {
                    mc.play()
                }
                for (i in 1..steps) {
                    val v = (0.05f + 0.95f * (i.toFloat() / steps)).coerceIn(0.05f, 1f)
                    mc.volume = v
                    delay(stepDelay)
                }
                mc.volume = 1f
            }
        }
    }

    fun addMomentAtCurrentPosition(label: String? = null) {
        val track = _playerState.value.currentTrack ?: return
        val posMs = mediaController?.currentPosition?.coerceAtLeast(0L) ?: _playerState.value.positionMs
        val totalSec = (posMs / 1000L).coerceAtLeast(0L)
        val formattedTime = "${totalSec / 60L}:${(totalSec % 60L).toString().padStart(2, '0')}"
        val resolvedLabel = label?.trim().takeUnless { it.isNullOrBlank() } ?: formattedTime
        scope.launch {
            libraryRepository.addSongMoment(
                trackId = track.id,
                timestampMs = posMs,
                label = resolvedLabel,
            )
        }
    }

    fun deleteSongMoment(momentId: Long) {
        scope.launch {
            libraryRepository.deleteSongMoment(momentId)
        }
    }

    fun toggleAbLoopPoint() {
        val pos = mediaController?.currentPosition?.coerceAtLeast(0L) ?: _playerState.value.positionMs
        _playerState.update { st ->
            val (nextA, nextB) = computeNextAbLoop(st.abLoopStartMs, st.abLoopEndMs, pos)
            st.copy(abLoopStartMs = nextA, abLoopEndMs = nextB)
        }
    }

    fun clearAbLoop() {
        _playerState.update { it.copy(abLoopStartMs = null, abLoopEndMs = null) }
    }

    private fun loadAndPlayTrack(rawTrack: Track, fadeIn: Boolean = false) {
        val track = resolveTrackWithOverride(rawTrack)
        flushListeningSlice()
        pendingListeningTrack = track
        crossfadeTriggeredTrackId = null
        preResolvedForTrackId = null
        smartAutoplayFetchedForId = null
        upcomingShuffleIndex = null
        lastEndedKey = null

        val resumeTargetPos = if (restoredSessionTrackId == track.id && restoredResumePositionMs > 1500L) {
            restoredResumePositionMs
        } else {
            0L
        }
        restoredSessionTrackId = null
        restoredResumePositionMs = 0L

        val mc = mediaController
        if (mc == null) {
            pendingTrackAfterConnect = track
            if (resumeTargetPos > 0L) {
                restoredSessionTrackId = track.id
                restoredResumePositionMs = resumeTargetPos
            }
            connectController()
            return
        }
        playJob?.cancel()
        fadeInJob?.cancel()
        _playerState.update {
            it.copy(
                currentTrack = track,
                isBuffering = true,
                positionMs = resumeTargetPos,
                durationMs = track.durationSec * 1000L,
                errorMessage = null,
                abLoopStartMs = null,
                abLoopEndMs = null,
            )
        }
        OrbiTuneWidgetProvider.requestUpdate(context)
        savePlaybackSessionSnapshot(resumeTargetPos)

        extractArtworkColors(track.thumbnailUrl)
        loadLyricsForTrack(track)
        scope.launch { libraryRepository.recordHistory(track) }

        playJob = scope.launch {
            try {
                val uriResult = resolvePlayableUri(track)
                uriResult.onSuccess { uri ->
                    runCatching {
                        val metadata = MediaMetadata.Builder()
                            .setTitle(track.title)
                            .setArtist(track.artist)
                            .setAlbumTitle(track.album)
                            .apply {
                                if (track.thumbnailUrl.isNotBlank()) {
                                    setArtworkUri(Uri.parse(track.thumbnailUrl))
                                }
                            }
                            .build()

                        val mediaItem = MediaItem.Builder()
                            .setMediaId(track.id)
                            .setUri(uri)
                            .setMediaMetadata(metadata)
                            .build()

                        syncControllerRepeatMode()
                        val safeSpeed = latestAudioConfig.playbackSpeed.coerceIn(0.5f, 2.0f)
                        val safePitch = latestAudioConfig.playbackPitch.coerceIn(0.5f, 2.0f)
                        mc.setPlaybackParameters(PlaybackParameters(safeSpeed, safePitch))
                        mc.setMediaItem(mediaItem)
                        mc.prepare()
                        if (resumeTargetPos > 1500L) {
                            mc.seekTo(resumeTargetPos)
                        }
                        if (fadeIn && latestAudioConfig.crossfadeSec > 0) {
                            startFadeIn(mc, latestAudioConfig.crossfadeSec)
                        } else {
                            mc.volume = 1f
                        }
                        mc.play()
                    }.onFailure { err ->
                        preResolvedUris.remove(track.id)
                        _playerState.update {
                            it.copy(
                                isBuffering = false,
                                isPlaying = false,
                                errorMessage = err.message ?: stringsProvider().errorLoadAudio,
                            )
                        }
                    }
                }.onFailure { err ->
                    _playerState.update {
                        it.copy(
                            isBuffering = false,
                            isPlaying = false,
                            errorMessage = err.message ?: stringsProvider().errorLoadAudio,
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _playerState.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        errorMessage = t.message ?: stringsProvider().errorLoadAudio,
                    )
                }
            }
        }
    }

    private fun startFadeIn(mc: MediaController, crossfadeSec: Int) {
        fadeInJob?.cancel()
        val durationMs = (crossfadeSec * 600L).coerceIn(500L, 2200L)
        fadeInJob = scope.launch {
            val steps = 14
            val stepDelay = durationMs / steps
            for (i in 1..steps) {
                mc.volume = (0.15f + 0.85f * (i.toFloat() / steps)).coerceIn(0.15f, 1f)
                delay(stepDelay)
            }
            mc.volume = 1f
        }
    }

    private fun resolveEffectiveAudioQuality(): AudioQuality {
        val cfg = latestAudioConfig
        return if (isOnWifiOrEthernet()) cfg.wifiQuality else cfg.cellularQuality
    }

    private fun isOnWifiOrEthernet(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return true
        val caps = cm.getNetworkCapabilities(net) ?: return true
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    private suspend fun resolvePlayableUri(track: Track): Result<Uri> {
        return try {
            if (track.isLocal && !track.localUri.isNullOrBlank()) {
                return Result.success(Uri.parse(track.localUri))
            }
            val cachedFile = musicDownloader.downloadedFile(track.id)
            if (cachedFile != null && cachedFile.exists()) {
                return Result.success(Uri.fromFile(cachedFile))
            }
            val preCached = preResolvedUris[track.id]
            if (preCached != null && SystemClock.elapsedRealtime() - preCached.second < 20 * 60_000L) {
                return Result.success(preCached.first)
            }
            val quality = resolveEffectiveAudioQuality()
            ytManager.resolveStreamUrl(track.id, quality).map { stream ->
                Uri.parse(stream.url).also { uri ->
                    preResolvedUris[track.id] = uri to SystemClock.elapsedRealtime()
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun downloadTrack(track: Track) {
        if (track.isLocal) return
        if (_activeDownloads.value.containsKey(track.id)) return

        scope.launch {
            _activeDownloads.update {
                it + (track.id to DownloadTaskState(track.id, track.title, track.artist, 0f))
            }
            val quality: AudioQuality = resolveEffectiveAudioQuality()
            val ref = SongRef(
                videoId = track.id,
                title = track.title,
                artist = track.artist,
                durationSeconds = track.durationSec,
            )
            val result = musicDownloader.download(
                song = ref,
                resolve = { videoId ->
                    ytManager.resolveStreamUrl(videoId, quality).getOrNull()
                },
                onProgress = { downloaded, total ->
                    val progress = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else -1f
                    _activeDownloads.update { map ->
                        val prev = map[track.id] ?: return@update map
                        map + (track.id to prev.copy(progress = progress))
                    }
                },
            )
            result.onSuccess {
                _activeDownloads.update { it - track.id }
                refreshDownloads()
            }.onFailure { err ->
                _activeDownloads.update {
                    it + (track.id to DownloadTaskState(
                        videoId = track.id,
                        title = track.title,
                        artist = track.artist,
                        progress = 0f,
                        isFailed = true,
                        errorMessage = err.message,
                    ))
                }
                delay(2500L)
                _activeDownloads.update { it - track.id }
            }
        }
    }

    fun cancelDownload(videoId: String) {
        musicDownloader.cancel(videoId)
        _activeDownloads.update { it - videoId }
    }

    fun deleteDownload(videoId: String) {
        scope.launch {
            musicDownloader.delete(videoId)
            refreshDownloads()
        }
    }

    fun clearDownloadError(videoId: String) {
        _activeDownloads.update { it - videoId }
    }

    fun startSleepTimer(minutes: Int, finishCurrentSong: Boolean) {
        sleepTimerJob?.cancel()
        if (minutes <= 0 && !finishCurrentSong) {
            cancelSleepTimer()
            return
        }
        val totalMs = minutes * 60_000L
        _sleepTimerState.value = SleepTimerState(
            isActive = true,
            remainingMillis = totalMs,
            finishCurrentSong = finishCurrentSong,
        )
        syncControllerRepeatMode()
        if (minutes > 0) {
            sleepTimerJob = scope.launch {
                var remaining = totalMs
                while (remaining > 0L) {
                    delay(1000L)
                    remaining = (remaining - 1000L).coerceAtLeast(0L)
                    _sleepTimerState.update { it.copy(remainingMillis = remaining) }
                    if (!_sleepTimerState.value.finishCurrentSong && remaining in 1L..15_000L) {
                        mediaController?.volume = (remaining.toFloat() / 15_000f).coerceIn(0.05f, 1f)
                    }
                }
                if (_sleepTimerState.value.finishCurrentSong && _playerState.value.isPlaying) {
                    return@launch
                }
                mediaController?.pause()
                cancelSleepTimer()
            }
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        _sleepTimerState.value = SleepTimerState()
        mediaController?.volume = 1f
        syncControllerRepeatMode()
    }

    private fun loadLyricsForTrack(track: Track) {
        lyricsJob?.cancel()
        translateJob?.cancel()
        if (track.isLocal) {
            _lyricsState.value = LyricsState(trackId = track.id, isLoading = false)
            return
        }
        _lyricsState.value = LyricsState(trackId = track.id, isLoading = true)
        lyricsJob = scope.launch {
            try {
                val lrc = withContext(Dispatchers.IO) {
                    LyricsEngine.getSyncedLyrics(
                        id = track.id,
                        title = track.title,
                        artist = track.artist,
                        album = track.album,
                        durationSeconds = track.durationSec,
                    )
                }
                if (lrc.isNullOrBlank()) {
                    val ytPlain = withContext(Dispatchers.IO) {
                        LyricsEngine.youTubeLyricsFetcher?.invoke(track.id)
                    }
                    _lyricsState.value = LyricsState(
                        trackId = track.id,
                        isLoading = false,
                        plainFallback = ytPlain,
                        providerName = if (!ytPlain.isNullOrBlank()) "YouTube Music" else null,
                    )
                    return@launch
                }

                applyParsedLyrics(
                    trackId = track.id,
                    rawLyrics = lrc,
                    durationMs = track.durationSec * 1000L,
                    providerName = inferLyricsSourceLabel(lrc),
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                _lyricsState.value = LyricsState(trackId = track.id, isLoading = false)
            }
        }
    }

    fun searchManualLyrics(queryTitle: String, queryArtist: String) {
        val currentTrack = _playerState.value.currentTrack ?: return
        val cleanTitle = queryTitle.trim()
        val cleanArtist = queryArtist.trim()
        if (cleanTitle.isEmpty() && cleanArtist.isEmpty()) return

        lyricsJob?.cancel()
        translateJob?.cancel()
        _lyricsState.update { it.copy(isSearchingManual = true, manualSearchError = null) }

        lyricsJob = scope.launch {
            try {
                val found = withContext(Dispatchers.IO) {
                    LyricsEngine.getSyncedLyrics(
                        id = currentTrack.id,
                        title = cleanTitle.ifBlank { currentTrack.title },
                        artist = cleanArtist,
                        album = null,
                        durationSeconds = currentTrack.durationSec,
                    )
                }
                if (found.isNullOrBlank()) {
                    _lyricsState.update {
                        it.copy(
                            isSearchingManual = false,
                            manualSearchError = stringsProvider().lyricsUnavailable,
                        )
                    }
                } else {
                    applyParsedLyrics(
                        trackId = currentTrack.id,
                        rawLyrics = found,
                        durationMs = currentTrack.durationSec * 1000L,
                        providerName = inferLyricsSourceLabel(found),
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                _lyricsState.update {
                    it.copy(
                        isSearchingManual = false,
                        manualSearchError = stringsProvider().lyricsUnavailable,
                    )
                }
            }
        }
    }

    private fun applyParsedLyrics(
        trackId: String,
        rawLyrics: String,
        durationMs: Long,
        providerName: String?,
    ) {
        val bundle = OrbiTuneLyricsParser.parseToOrbiTuneLines(rawLyrics, durationMs)
        if (bundle.lines.isEmpty()) {
            _lyricsState.value = LyricsState(
                trackId = trackId,
                isLoading = false,
                isSearchingManual = false,
                plainFallback = bundle.plainFallback,
                providerName = providerName,
            )
        } else {
            _lyricsState.value = LyricsState(
                trackId = trackId,
                isLoading = false,
                isSearchingManual = false,
                lines = bundle.lines,
                hasWordTimings = bundle.hasWordTimings,
                providerName = providerName,
            )
            updateActiveLyricIndices(_playerState.value.positionMs)
            applyTranslationsIfEnabled()
        }
    }

    private fun inferLyricsSourceLabel(raw: String): String = when {
        raw.contains("<tt", ignoreCase = true) -> "BetterLyrics TTML"
        raw.contains("LyricContent=\"") -> "QQ Music QRC"
        LyricsEngine.hasWordTimings(raw) -> "OrbiTune Word-Sync"
        else -> "Synced LRC"
    }

    private fun applyTranslationsIfEnabled() {
        translateJob?.cancel()
        val st = _lyricsState.value
        val trackId = st.trackId ?: return
        if (st.lines.isEmpty()) return

        val wantTranslate = latestNpConfig.lyricsTranslationEnabled
        val wantRomanize = latestNpConfig.lyricsRomanizationEnabled
        val targetLang = latestNpConfig.lyricsTranslationLang

        if (!wantTranslate && !wantRomanize) {
            if (st.lines.any { it.translatedText != null || it.romanizedText != null } || st.isTranslating) {
                _lyricsState.update { current ->
                    current.copy(
                        isTranslating = false,
                        translationLang = null,
                        lines = current.lines.map { it.copy(translatedText = null, romanizedText = null) },
                    )
                }
            }
            return
        }

        translateJob = scope.launch {
            _lyricsState.update { it.copy(isTranslating = true, translationLang = targetLang) }
            val texts = st.lines.map { line ->
                if (line.isInstrumental) "" else line.text.ifBlank { line.words.joinToString(" ") { it.text } }
            }
            val translated = LyricsTranslator.translateLines(
                trackId = trackId,
                lines = texts,
                targetLang = targetLang,
                wantTranslation = wantTranslate,
                wantRomanization = wantRomanize,
            )
            _lyricsState.update { current ->
                if (current.trackId != trackId) return@update current
                val updatedLines = if (translated.size == current.lines.size) {
                    current.lines.mapIndexed { idx, line ->
                        if (line.isInstrumental) {
                            line
                        } else {
                            line.copy(
                                translatedText = if (wantTranslate) translated[idx].translatedText else null,
                                romanizedText = if (wantRomanize) translated[idx].romanizedText else null,
                            )
                        }
                    }
                } else {
                    current.lines
                }
                current.copy(
                    isTranslating = false,
                    translationLang = if (wantTranslate) targetLang else null,
                    lines = updatedLines,
                )
            }
        }
    }

    private fun updateActiveLyricIndices(positionMs: Long) {
        val state = _lyricsState.value
        val lines = state.lines
        if (lines.isEmpty()) return

        val activeTrackId = state.trackId ?: _playerState.value.currentTrack?.id
        val adjustedPosMs = (positionMs + effectiveLyricsOffsetMs(activeTrackId)).coerceAtLeast(0L)
        val lineIdx = OrbiTuneLyricsParser.findActiveLineIndex(lines, adjustedPosMs)

        var wordIdx = -1
        if (lineIdx >= 0 && !lines[lineIdx].isInstrumental) {
            val words = lines[lineIdx].words
            for (j in words.indices) {
                if (words[j].startMs <= adjustedPosMs) {
                    wordIdx = j
                } else {
                    break
                }
            }
        }

        if (lineIdx != state.activeLineIndex || wordIdx != state.activeWordIndex) {
            _lyricsState.update {
                it.copy(activeLineIndex = lineIdx, activeWordIndex = wordIdx)
            }
        }
    }

    private fun extractArtworkColors(url: String) {
        if (url.isBlank()) {
            _playerState.update {
                it.copy(gradientColors = listOf(Color(0xFF1F3B5C), Color(0xFF3E6CA6), Color(0xFF122033)))
            }
            return
        }
        scope.launch(Dispatchers.IO) {
            runCatching {
                val req = ImageRequest.Builder(context)
                    .data(url)
                    .allowHardware(false)
                    .build()
                val res = imageLoader.execute(req) as? SuccessResult ?: return@runCatching
                val bitmap = (res.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching
                val palette = Palette.from(bitmap).generate()
                val primaryBg = palette.dominantSwatch?.rgb
                    ?: palette.mutedSwatch?.rgb
                    ?: palette.vibrantSwatch?.rgb
                    ?: 0xFF284B76.toInt()
                val midTint = palette.mutedSwatch?.rgb
                    ?: palette.lightMutedSwatch?.rgb
                    ?: palette.vibrantSwatch?.rgb
                    ?: primaryBg
                val deepTint = palette.darkMutedSwatch?.rgb
                    ?: palette.darkVibrantSwatch?.rgb
                    ?: primaryBg
                _playerState.update {
                    it.copy(gradientColors = listOf(Color(primaryBg), Color(midTint), Color(deepTint)))
                }
            }
        }
    }

    companion object {
        fun shouldUseNativeRepeatOne(
            playerState: PlayerUiState,
            sleepTimer: SleepTimerState,
        ): Boolean {
            if (sleepTimer.isActive && sleepTimer.finishCurrentSong) return false
            return playerState.repeatMode == RepeatMode.ONE ||
                (playerState.repeatMode == RepeatMode.ALL && playerState.queue.size <= 1)
        }

        fun computeNextAbLoop(
            startMs: Long?,
            endMs: Long?,
            posMs: Long,
        ): Pair<Long?, Long?> {
            val safePos = posMs.coerceAtLeast(0L)
            return when {
                startMs == null -> safePos to null
                endMs == null -> {
                    if (safePos > startMs + 300L) startMs to safePos else null to null
                }
                else -> null to null
            }
        }

        fun computeVibeMatchedUpcoming(seed: Track?, upcoming: List<Track>): List<Track> {
            val deduped = upcoming.distinctBy { it.id }
            if (deduped.size <= 1) return deduped
            val pool = deduped.toMutableList()
            val result = ArrayList<Track>(pool.size)
            var prevArtist = seed?.artist?.trim().orEmpty().lowercase()
            var prevDur = seed?.durationSec ?: (pool.first().durationSec)
            val seedTokens = prevArtist.split(" ", ",", "&", "feat.", "ft.")
                .map { it.trim() }
                .filter { it.length >= 3 }
                .toSet()

            while (pool.isNotEmpty()) {
                var bestIdx = 0
                var bestScore = Int.MAX_VALUE
                for (i in pool.indices) {
                    val c = pool[i]
                    val cArtist = c.artist.trim().lowercase()
                    val sameAsPrev = prevArtist.isNotEmpty() && cArtist == prevArtist
                    val artistPenalty = if (sameAsPrev) 50 else 0
                    val durDiff = kotlin.math.abs((c.durationSec - prevDur))
                    val durPenalty = (durDiff / 12).coerceAtMost(35)
                    val matchesSeedVibe = seedTokens.any { tok -> cArtist.contains(tok) }
                    val seedBonus = if (matchesSeedVibe && !sameAsPrev) -15 else 0
                    val score = artistPenalty + durPenalty + seedBonus
                    if (score < bestScore) {
                        bestScore = score
                        bestIdx = i
                    }
                }
                val chosen = pool.removeAt(bestIdx)
                result.add(chosen)
                prevArtist = chosen.artist.trim().lowercase()
                if (chosen.durationSec > 0) prevDur = chosen.durationSec
            }
            return result
        }
    }
}
