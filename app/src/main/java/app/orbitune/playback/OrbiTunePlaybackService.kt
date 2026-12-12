package app.orbitune.playback

import android.app.KeyguardManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import app.orbitune.MainActivity
import app.orbitune.OrbiTuneApp
import app.orbitune.R
import app.orbitune.data.model.RepeatMode
import app.orbitune.overlay.canDrawSystemOverlays
import app.orbitune.ui.screens.player.LockScreenLyricsActivity
import app.orbitune.widget.OrbiTuneWidgetProvider
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.concurrent.CopyOnWriteArrayList

class OrbiTunePlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var overrideMediaMetadata: MediaMetadata? = null

    @Volatile
    private var lockScreenFullModeEnabled: Boolean = false

    private var screenOnReceiver: BroadcastReceiver? = null
    private var shakeDetector: ShakeDetector? = null
    private val sessionListeners = CopyOnWriteArrayList<Player.Listener>()

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val app = application as? OrbiTuneApp
        val spectrumProcessor = app?.takeIf { it.isInitialized }?.spectrumAudioProcessor ?: SpectrumAudioProcessor()

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(spectrumProcessor))
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
            }
        }

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        player = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        if (app != null && app.isInitialized) {
            app.audioEffects.attachToSession(player.audioSessionId)
        }
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (app != null && app.isInitialized) {
                    app.audioEffects.attachToSession(audioSessionId)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    app?.takeIf { it.isInitialized }?.playbackManager?.notifyTrackEndedFromService()
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION) {
                    app?.takeIf { it.isInitialized }?.playbackManager
                        ?.notifyAutoTransitionFromService(newPosition.positionMs)
                }
            }
        })

        val forwardingPlayer = object : ForwardingPlayer(player) {
            override fun addListener(listener: Player.Listener) {
                sessionListeners.addIfAbsent(listener)
                super.addListener(listener)
            }

            override fun removeListener(listener: Player.Listener) {
                sessionListeners.remove(listener)
                super.removeListener(listener)
            }

            override fun getMediaMetadata(): MediaMetadata {
                return overrideMediaMetadata ?: super.getMediaMetadata()
            }

            override fun isCommandAvailable(command: Int): Boolean {
                val pm = app?.takeIf { it.isInitialized }?.playbackManager
                return when (command) {
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> pm?.hasNextTrack() ?: false
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> pm?.hasPreviousTrack() ?: false
                    else -> super.isCommandAvailable(command)
                }
            }

            override fun getAvailableCommands(): Player.Commands {
                val pm = app?.takeIf { it.isInitialized }?.playbackManager
                val base = super.getAvailableCommands().buildUpon()
                if (pm?.hasNextTrack() == true) {
                    base.add(Player.COMMAND_SEEK_TO_NEXT)
                    base.add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                }
                if (pm?.hasPreviousTrack() == true) {
                    base.add(Player.COMMAND_SEEK_TO_PREVIOUS)
                    base.add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                }
                return base.build()
            }

            override fun hasNextMediaItem(): Boolean =
                app?.takeIf { it.isInitialized }?.playbackManager?.hasNextTrack() ?: false

            override fun hasPreviousMediaItem(): Boolean =
                app?.takeIf { it.isInitialized }?.playbackManager?.hasPreviousTrack() ?: false

            override fun seekToNext() {
                app?.takeIf { it.isInitialized }?.playbackManager?.skipNext()
            }

            override fun seekToNextMediaItem() {
                app?.takeIf { it.isInitialized }?.playbackManager?.skipNext()
            }

            override fun seekToPrevious() {
                app?.takeIf { it.isInitialized }?.playbackManager?.skipPrevious()
            }

            override fun seekToPreviousMediaItem() {
                app?.takeIf { it.isInitialized }?.playbackManager?.skipPrevious()
            }
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val sessionPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val sessionCallback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
            ): MediaSession.ConnectionResult {
                val defaultResult = super.onConnect(session, controller)
                val availableSessionCommands = defaultResult.availableSessionCommands.buildUpon()
                    .add(SessionCommand(CMD_TOGGLE_SHUFFLE, Bundle.EMPTY))
                    .add(SessionCommand(CMD_CYCLE_REPEAT, Bundle.EMPTY))
                    .add(SessionCommand(CMD_TOGGLE_FAVORITE, Bundle.EMPTY))
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(availableSessionCommands)
                    .setAvailablePlayerCommands(defaultResult.availablePlayerCommands)
                    .build()
            }

            override fun onPostConnect(session: MediaSession, controller: MediaSession.ControllerInfo) {
                super.onPostConnect(session, controller)
                if (app != null && app.isInitialized) {
                    val ps = app.playbackManager.playerState.value
                    val tid = ps.currentTrack?.id
                    val isFav = tid != null &&
                        app.playbackManager.isTrackFavorite(tid)
                    session.setCustomLayout(
                        controller,
                        buildNotificationButtons(
                            app = app,
                            shuffleEnabled = ps.shuffleEnabled,
                            repeatMode = ps.repeatMode,
                            isFavorite = isFav,
                        ),
                    )
                }
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle,
            ): ListenableFuture<SessionResult> {
                if (app != null && app.isInitialized) {
                    when (customCommand.customAction) {
                        CMD_TOGGLE_SHUFFLE -> app.playbackManager.toggleShuffle()
                        CMD_CYCLE_REPEAT -> app.playbackManager.cycleRepeat()
                        CMD_TOGGLE_FAVORITE -> {
                            val track = app.playbackManager.playerState.value.currentTrack
                            if (track != null) {
                                serviceScope.launch {
                                    val isNowFav = app.libraryRepository.toggleFavorite(track)
                                    if (!track.isLocal && !app.ytManager.youtube.cookie.isNullOrBlank()) {
                                        app.ytManager.setLiked(track.id, isNowFav)
                                    }
                                }
                            }
                        }
                    }
                }
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
        }

        mediaSession = MediaSession.Builder(this, forwardingPlayer)
            .setSessionActivity(sessionPendingIntent)
            .setCallback(sessionCallback)
            .build()

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(OrbiTuneApp.PLAYBACK_CHANNEL_ID)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_stat_orbitune)
            }
        setMediaNotificationProvider(notificationProvider)

        if (app != null && app.isInitialized) {
            shakeDetector = ShakeDetector(this) {
                if (app.isInitialized && app.playbackManager.playerState.value.isPlaying) {
                    app.playbackManager.skipNext()
                }
            }
            observeNotificationAndLockScreenState(app)
            registerLockScreenWakeReceiver(app)
        }
    }

    private fun registerLockScreenWakeReceiver(app: OrbiTuneApp) {
        if (screenOnReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != Intent.ACTION_SCREEN_ON) return
                if (!app.isInitialized || !lockScreenFullModeEnabled) return
                val ps = app.playbackManager.playerState.value
                if (!ps.isPlaying || ps.currentTrack == null) return
                val km = getSystemService(KeyguardManager::class.java)
                if (km?.isKeyguardLocked != true) return
                if (!canDrawSystemOverlays(this@OrbiTunePlaybackService)) return
                runCatching {
                    val launch = Intent(this@OrbiTunePlaybackService, LockScreenLyricsActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP,
                        )
                    }
                    startActivity(launch)
                }
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                receiver,
                IntentFilter(Intent.ACTION_SCREEN_ON),
                ContextCompat.RECEIVER_EXPORTED,
            )
            screenOnReceiver = receiver
        }
    }

    @OptIn(UnstableApi::class)
    private fun observeNotificationAndLockScreenState(app: OrbiTuneApp) {
        serviceScope.launch {
            combine(
                app.playbackManager.playerState,
                app.playbackManager.sleepTimerState,
            ) { ps, sleep ->
                PlaybackManager.shouldUseNativeRepeatOne(ps, sleep)
            }.collect { useNativeRepeatOne ->
                val exoRepeat = if (useNativeRepeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                if (player.repeatMode != exoRepeat) {
                    player.repeatMode = exoRepeat
                }
            }
        }

        serviceScope.launch {
            app.prefs.audioPlaybackConfig.collect { cfg ->
                if (player.skipSilenceEnabled != cfg.skipSilenceEnabled) {
                    player.skipSilenceEnabled = cfg.skipSilenceEnabled
                }
                app.audioEffects.setLoudnessLimiterEnabled(cfg.loudnessLimiterEnabled)
            }
        }

        serviceScope.launch {
            combine(
                app.playbackManager.playerState,
                app.prefs.audioPlaybackConfig,
            ) { ps, cfg ->
                ps.isPlaying && cfg.shakeToSkipEnabled
            }.collect { active ->
                if (active) shakeDetector?.start() else shakeDetector?.stop()
            }
        }

        serviceScope.launch {
            combine(
                app.playbackManager.playerState,
                app.libraryRepository.favorites,
                app.currentStrings,
            ) { ps, favs, _ ->
                val fav = ps.currentTrack?.id?.let { tid -> favs.any { it.id == tid } } == true
                Triple(ps.shuffleEnabled, ps.repeatMode, fav)
            }.collect { (shuffle, repeat, fav) ->
                mediaSession?.setCustomLayout(
                    buildNotificationButtons(app, shuffle, repeat, fav),
                )
                OrbiTuneWidgetProvider.requestUpdate(this@OrbiTunePlaybackService)
            }
        }

        serviceScope.launch {
            var lastMetadataKey = ""
            combine(
                app.playbackManager.playerState,
                app.playbackManager.lyricsState,
                app.prefs.nowPlayingConfig,
            ) { ps, ls, cfg ->
                lockScreenFullModeEnabled = cfg.lockScreenFullModeEnabled
                Triple(ps, ls, cfg)
            }.collect { (ps, ls, cfg) ->
                val track = ps.currentTrack
                if (track == null) {
                    overrideMediaMetadata = null
                    lastMetadataKey = ""
                    return@collect
                }
                val activeLine = ls.lines.getOrNull(ls.activeLineIndex)
                val showLyric = cfg.lockScreenLyricsEnabled &&
                    ps.isPlaying &&
                    ls.trackId == track.id &&
                    activeLine != null &&
                    !activeLine.isInstrumental &&
                    activeLine.text.isNotBlank()

                val artistOrLyric = if (showLyric) {
                    val tr = activeLine?.translatedText?.takeIf { cfg.lyricsTranslationEnabled && it.isNotBlank() }
                    if (tr != null) "${activeLine!!.text} • $tr" else activeLine!!.text
                } else {
                    track.artist
                }

                val key = "${track.id}|$showLyric|$artistOrLyric"
                if (key == lastMetadataKey) return@collect
                lastMetadataKey = key

                val meta = MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(artistOrLyric)
                    .setSubtitle(if (showLyric) track.artist else track.album)
                    .setAlbumTitle(track.album)
                    .apply {
                        if (track.thumbnailUrl.isNotBlank()) {
                            setArtworkUri(Uri.parse(track.thumbnailUrl))
                        }
                    }
                    .build()

                overrideMediaMetadata = meta
                sessionListeners.forEach { listener ->
                    listener.onMediaMetadataChanged(meta)
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun buildNotificationButtons(
        app: OrbiTuneApp,
        shuffleEnabled: Boolean,
        repeatMode: RepeatMode,
        isFavorite: Boolean,
    ): List<CommandButton> {
        val strings = app.currentStrings.value

        val shuffleIcon = if (shuffleEnabled) R.drawable.ic_notif_shuffle_on else R.drawable.ic_notif_shuffle
        val repeatIcon = when (repeatMode) {
            RepeatMode.OFF -> R.drawable.ic_notif_repeat
            RepeatMode.ALL -> R.drawable.ic_notif_repeat_on
            RepeatMode.ONE -> R.drawable.ic_notif_repeat_one
        }
        val favIcon = if (isFavorite) R.drawable.ic_notif_favorite else R.drawable.ic_notif_favorite_border

        val shuffleBtn = CommandButton.Builder()
            .setSessionCommand(SessionCommand(CMD_TOGGLE_SHUFFLE, Bundle.EMPTY))
            .setIconResId(shuffleIcon)
            .setDisplayName(strings.notifShuffle)
            .build()

        val repeatBtn = CommandButton.Builder()
            .setSessionCommand(SessionCommand(CMD_CYCLE_REPEAT, Bundle.EMPTY))
            .setIconResId(repeatIcon)
            .setDisplayName(strings.notifRepeat)
            .build()

        val favBtn = CommandButton.Builder()
            .setSessionCommand(SessionCommand(CMD_TOGGLE_FAVORITE, Bundle.EMPTY))
            .setIconResId(favIcon)
            .setDisplayName(strings.notifFavorite)
            .build()

        return listOf(shuffleBtn, repeatBtn, favBtn)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_WAKE_ALARM_START) {
            val fadeSec = intent.getIntExtra(EXTRA_WAKE_FADE_SEC, 30)
            val app = application as? OrbiTuneApp
            if (app != null && app.isInitialized) {
                app.playbackManager.startGentleWakePlayback(fadeSec)
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaSession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        shakeDetector?.stop()
        shakeDetector = null
        screenOnReceiver?.let { runCatching { unregisterReceiver(it) } }
        screenOnReceiver = null
        serviceScope.cancel()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    companion object {
        const val CMD_TOGGLE_SHUFFLE = "app.orbitune.action.TOGGLE_SHUFFLE"
        const val CMD_CYCLE_REPEAT = "app.orbitune.action.CYCLE_REPEAT"
        const val CMD_TOGGLE_FAVORITE = "app.orbitune.action.TOGGLE_FAVORITE"
        const val ACTION_WAKE_ALARM_START = "app.orbitune.action.WAKE_ALARM_START"
        const val EXTRA_WAKE_FADE_SEC = "extra_wake_fade_sec"
    }
}
