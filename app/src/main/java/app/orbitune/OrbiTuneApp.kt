package app.orbitune

import android.app.Activity
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import app.orbitune.core.YouTubeClientManager
import app.orbitune.data.backup.BackupManager
import app.orbitune.data.db.LibraryRepository
import app.orbitune.data.db.OrbiTuneDatabase
import app.orbitune.data.local.LocalAudioRepository
import app.orbitune.data.prefs.OrbiTunePreferences
import app.orbitune.data.model.FloatingLyricsConfig
import app.orbitune.i18n.AppLanguage
import app.orbitune.i18n.AppStrings
import app.orbitune.i18n.IndonesianStrings
import app.orbitune.i18n.stringsFor
import app.orbitune.overlay.FloatingLyricsController
import app.orbitune.overlay.IslandConfig
import app.orbitune.overlay.SystemDynamicIslandController
import app.orbitune.playback.AmbientSoundEngine
import app.orbitune.playback.OrbiTuneAudioEffects
import app.orbitune.playback.PlaybackManager
import app.orbitune.playback.SpectrumAudioProcessor
import com.lehzz.unduh.MusicDownloader
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class OrbiTuneApp : Application() {

    private val appScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, _ -> },
    )

    @Volatile
    var isInitialized: Boolean = false
        private set

    lateinit var prefs: OrbiTunePreferences
        private set
    lateinit var database: OrbiTuneDatabase
        private set
    lateinit var libraryRepository: LibraryRepository
        private set
    lateinit var localAudioRepository: LocalAudioRepository
        private set
    lateinit var backupManager: BackupManager
        private set
    lateinit var ytManager: YouTubeClientManager
        private set
    lateinit var musicDownloader: MusicDownloader
        private set
    lateinit var spectrumAudioProcessor: SpectrumAudioProcessor
        private set
    lateinit var audioEffects: OrbiTuneAudioEffects
        private set
    lateinit var ambientSoundEngine: AmbientSoundEngine
        private set
    lateinit var playbackManager: PlaybackManager
        private set
    lateinit var systemDynamicIslandController: SystemDynamicIslandController
        private set
    lateinit var floatingLyricsController: FloatingLyricsController
        private set

    private val _isAppInForeground = MutableStateFlow(true)
    val isAppInForeground: StateFlow<Boolean> = _isAppInForeground.asStateFlow()

    private val _currentLanguage = MutableStateFlow(AppLanguage.INDONESIAN)
    val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

    private val _currentStrings = MutableStateFlow<AppStrings>(IndonesianStrings)
    val currentStrings: StateFlow<AppStrings> = _currentStrings.asStateFlow()

    private var startedActivityCount = 0

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        instance = this
        createNotificationChannel()

        prefs = OrbiTunePreferences(this)
        database = OrbiTuneDatabase.create(this)
        libraryRepository = LibraryRepository(database)
        localAudioRepository = LocalAudioRepository(this)
        backupManager = BackupManager(this, libraryRepository)

        ytManager = YouTubeClientManager()
        ytManager.wireLyricsEngine()

        musicDownloader = MusicDownloader(this)
        spectrumAudioProcessor = SpectrumAudioProcessor()
        audioEffects = OrbiTuneAudioEffects(prefs, this)
        ambientSoundEngine = AmbientSoundEngine(prefs)
        ambientSoundEngine.startObserving()

        playbackManager = PlaybackManager(
            context = this,
            ytManager = ytManager,
            musicDownloader = musicDownloader,
            libraryRepository = libraryRepository,
            prefs = prefs,
            spectrumProcessor = spectrumAudioProcessor,
            stringsProvider = { _currentStrings.value },
            audioEffects = audioEffects,
        )

        val islandConfigState = prefs.islandConfig.stateIn(
            scope = appScope,
            started = SharingStarted.Eagerly,
            initialValue = IslandConfig(),
        )
        systemDynamicIslandController = SystemDynamicIslandController(
            context = this,
            playbackManager = playbackManager,
            configFlow = islandConfigState,
            foregroundFlow = isAppInForeground,
            stringsFlow = currentStrings,
            onSaveConfig = { updated -> prefs.updateIslandConfig(updated) },
        )
        systemDynamicIslandController.startObserving()

        val floatingLyricsState = prefs.floatingLyricsConfig.stateIn(
            scope = appScope,
            started = SharingStarted.Eagerly,
            initialValue = FloatingLyricsConfig(),
        )
        floatingLyricsController = FloatingLyricsController(
            context = this,
            playbackManager = playbackManager,
            configFlow = floatingLyricsState,
            foregroundFlow = isAppInForeground,
            onSaveConfig = { updated -> prefs.updateFloatingLyricsConfig(updated) },
        )
        floatingLyricsController.startObserving()

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {
                startedActivityCount++
                _isAppInForeground.value = startedActivityCount > 0
            }
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {
                startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
                _isAppInForeground.value = startedActivityCount > 0
            }
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })

        appScope.launch {
            prefs.ytCookie.collectLatest { cookie ->
                ytManager.updateCookie(cookie)
            }
        }

        appScope.launch {
            prefs.appLanguage.collectLatest { lang ->
                val resolved = stringsFor(lang)
                _currentLanguage.value = lang
                _currentStrings.value = resolved
                ytManager.updateLanguage(lang, resolved)
            }
        }

        isInitialized = true
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                PLAYBACK_CHANNEL_ID,
                getString(R.string.notification_channel_playback),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "OrbiTune media playback controls"
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    companion object {
        const val PLAYBACK_CHANNEL_ID = "orbitune_playback"
        lateinit var instance: OrbiTuneApp
            private set
    }
}
