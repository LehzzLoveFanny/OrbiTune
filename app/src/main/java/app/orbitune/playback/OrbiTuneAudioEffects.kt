package app.orbitune.playback

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.os.Build
import android.os.Handler
import android.os.Looper
import app.orbitune.data.model.AudioRouteType
import app.orbitune.data.model.DeviceEqProfile
import app.orbitune.data.model.EqBandUi
import app.orbitune.data.model.EqualizerState
import app.orbitune.data.prefs.OrbiTunePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class OrbiTuneAudioEffects(
    private val prefs: OrbiTunePreferences,
    private val context: Context? = null,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var presetReverb: PresetReverb? = null
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var normalizationEnabled: Boolean = false
    private var reverbEnabled: Boolean = false
    private var loudnessLimiterEnabled: Boolean = false
    private var currentSessionId: Int = 0

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    private val _currentAudioRoute = MutableStateFlow(detectCurrentAudioRoute())
    val currentAudioRoute: StateFlow<AudioRouteType> = _currentAudioRoute.asStateFlow()

    private var audioManager: AudioManager? = null
    private var deviceCallback: AudioDeviceCallback? = null

    init {
        registerRouteMonitor()
    }

    private fun registerRouteMonitor() {
        val ctx = context ?: return
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        audioManager = am
        _currentAudioRoute.value = detectRouteFromManager(am)
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                _currentAudioRoute.value = detectRouteFromManager(am)
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                _currentAudioRoute.value = detectRouteFromManager(am)
            }
        }
        deviceCallback = callback
        runCatching {
            am.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
        }
    }

    private fun detectCurrentAudioRoute(): AudioRouteType {
        val ctx = context ?: return AudioRouteType.SPEAKER
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return AudioRouteType.SPEAKER
        return detectRouteFromManager(am)
    }

    private fun detectRouteFromManager(am: AudioManager): AudioRouteType {
        val outputs = runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull()
            ?: return AudioRouteType.SPEAKER
        val hasBluetooth = outputs.any { dev ->
            dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
        }
        if (hasBluetooth) return AudioRouteType.BLUETOOTH
        val hasWired = outputs.any { dev ->
            dev.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                dev.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                dev.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                dev.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                dev.type == AudioDeviceInfo.TYPE_LINE_ANALOG
        }
        if (hasWired) return AudioRouteType.WIRED
        return AudioRouteType.SPEAKER
    }

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == currentSessionId) return
        releaseSessionEffects()
        currentSessionId = audioSessionId

        scope.launch {
            val saved = prefs.eqSavedSettings.first()
            val audioCfg = prefs.audioPlaybackConfig.first()
            normalizationEnabled = audioCfg.volumeNormalization
            reverbEnabled = audioCfg.reverbEnabled
            loudnessLimiterEnabled = audioCfg.loudnessLimiterEnabled
            val routeProfile = if (audioCfg.autoEqProfileEnabled) {
                prefs.getDeviceEqProfiles()[_currentAudioRoute.value]
            } else {
                null
            }
            initEffects(
                sessionId = audioSessionId,
                savedEnabled = routeProfile?.enabled ?: saved.first,
                savedBass = routeProfile?.bassStrength ?: saved.second,
                savedBands = routeProfile?.bandLevels?.takeIf { it.isNotEmpty() } ?: saved.third,
                normalize = audioCfg.volumeNormalization,
                reverb = audioCfg.reverbEnabled,
                limiter = audioCfg.loudnessLimiterEnabled,
            )
        }
    }

    fun currentEqProfileSnapshot(route: AudioRouteType = _currentAudioRoute.value): DeviceEqProfile {
        val st = _state.value
        return DeviceEqProfile(
            route = route,
            enabled = st.enabled,
            bassStrength = st.bassBoostStrength,
            bandLevels = st.bands.map { it.levelMb },
        )
    }

    fun applyDeviceEqProfile(profile: DeviceEqProfile) {
        val eq = equalizer
        if (eq == null) {
            scope.launch {
                prefs.saveEqualizer(profile.enabled, profile.bassStrength, profile.bandLevels)
            }
            return
        }
        runCatching {
            eq.enabled = profile.enabled
            bassBoost?.let { bb ->
                bb.enabled = profile.enabled
                if (bb.strengthSupported) {
                    bb.setStrength(profile.bassStrength.coerceIn(0, 1000).toShort())
                }
            }
            val range = eq.bandLevelRange
            val minMb = range.getOrNull(0) ?: -1500
            val maxMb = range.getOrNull(1) ?: 1500
            val numBands = eq.numberOfBands.toInt()
            for (i in 0 until numBands) {
                val target = profile.bandLevels.getOrNull(i)?.coerceIn(minMb, maxMb) ?: 0
                eq.setBandLevel(i.toShort(), target)
            }
        }
        refreshState(
            enabled = profile.enabled,
            bass = profile.bassStrength.coerceIn(0, 1000),
            presetIdx = -1,
        )
        persist()
    }

    private fun initEffects(
        sessionId: Int,
        savedEnabled: Boolean,
        savedBass: Int,
        savedBands: List<Short>,
        normalize: Boolean,
        reverb: Boolean,
        limiter: Boolean,
    ) {
        runCatching {
            val eq = Equalizer(0, sessionId).apply { enabled = savedEnabled }
            val bb = runCatching {
                BassBoost(0, sessionId).apply {
                    enabled = savedEnabled
                    if (strengthSupported) {
                        setStrength(savedBass.coerceIn(0, 1000).toShort())
                    }
                }
            }.getOrNull()
            val targetGainMb = when {
                normalize && limiter -> 140
                normalize -> 280
                else -> 0
            }
            val le = runCatching {
                LoudnessEnhancer(sessionId).apply {
                    setTargetGain(targetGainMb)
                    enabled = normalize
                }
            }.getOrNull()
            val rv = runCatching {
                PresetReverb(0, sessionId).apply {
                    preset = PresetReverb.PRESET_LARGEHALL
                    enabled = reverb
                }
            }.getOrNull()
            val dp = if (limiter) createPeakLimiter(sessionId, enabled = true) else null

            equalizer = eq
            bassBoost = bb
            loudnessEnhancer = le
            presetReverb = rv
            dynamicsProcessing = dp

            val range = eq.bandLevelRange
            val minMb = range.getOrNull(0) ?: -1500
            val maxMb = range.getOrNull(1) ?: 1500
            val numBands = eq.numberOfBands.toInt()
            for (i in 0 until numBands) {
                val target = savedBands.getOrNull(i)?.coerceIn(minMb, maxMb)
                if (target != null) {
                    eq.setBandLevel(i.toShort(), target)
                }
            }
            refreshState(enabled = savedEnabled, bass = savedBass, presetIdx = -1)
        }.onFailure {
            _state.value = EqualizerState(isAvailable = false)
        }
    }

    private fun createPeakLimiter(sessionId: Int, enabled: Boolean): DynamicsProcessing? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        return runCatching {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                1,
                false,
                0,
                false,
                0,
                false,
                0,
                true,
            ).build()
            DynamicsProcessing(0, sessionId, config).apply {
                setLimiterAllChannelsTo(
                    DynamicsProcessing.Limiter(
                        true,
                        true,
                        0,
                        8f,
                        75f,
                        8f,
                        -1.5f,
                        0f,
                    ),
                )
                this.enabled = enabled
            }
        }.getOrNull()
    }

    fun setNormalizationEnabled(enabled: Boolean) {
        normalizationEnabled = enabled
        val gainMb = when {
            enabled && loudnessLimiterEnabled -> 140
            enabled -> 280
            else -> 0
        }
        val le = loudnessEnhancer
        if (le == null && currentSessionId > 0) {
            loudnessEnhancer = runCatching {
                LoudnessEnhancer(currentSessionId).apply {
                    setTargetGain(gainMb)
                    this.enabled = enabled
                }
            }.getOrNull()
        } else {
            runCatching {
                le?.setTargetGain(gainMb)
                le?.enabled = enabled
            }
        }
    }

    fun setLoudnessLimiterEnabled(enabled: Boolean) {
        loudnessLimiterEnabled = enabled
        val dp = dynamicsProcessing
        if (dp == null && currentSessionId > 0 && enabled) {
            dynamicsProcessing = createPeakLimiter(currentSessionId, enabled = true)
        } else {
            runCatching { dp?.enabled = enabled }
        }
        if (normalizationEnabled) {
            setNormalizationEnabled(true)
        }
    }

    fun setReverbEnabled(enabled: Boolean) {
        reverbEnabled = enabled
        val rv = presetReverb
        if (rv == null && currentSessionId > 0 && enabled) {
            presetReverb = runCatching {
                PresetReverb(0, currentSessionId).apply {
                    preset = PresetReverb.PRESET_LARGEHALL
                    this.enabled = true
                }
            }.getOrNull()
        } else {
            runCatching {
                rv?.preset = PresetReverb.PRESET_LARGEHALL
                rv?.enabled = enabled
            }
        }
    }

    fun setEnabled(enabled: Boolean) {
        runCatching {
            equalizer?.enabled = enabled
            bassBoost?.enabled = enabled
        }
        refreshState(enabled = enabled, bass = _state.value.bassBoostStrength, presetIdx = _state.value.currentPresetIndex)
        persist()
    }

    fun setBandLevel(bandIndex: Short, levelMb: Short) {
        val eq = equalizer ?: return
        val range = eq.bandLevelRange
        val minMb = range.getOrNull(0) ?: -1500
        val maxMb = range.getOrNull(1) ?: 1500
        val clamped = levelMb.coerceIn(minMb, maxMb)
        runCatching { eq.setBandLevel(bandIndex, clamped) }
        refreshState(enabled = _state.value.enabled, bass = _state.value.bassBoostStrength, presetIdx = -1)
        persist()
    }

    fun applyPreset(presetIndex: Int) {
        val eq = equalizer ?: return
        if (presetIndex < 0 || presetIndex >= eq.numberOfPresets) return
        runCatching {
            eq.usePreset(presetIndex.toShort())
            eq.enabled = true
            bassBoost?.enabled = true
        }
        refreshState(enabled = true, bass = _state.value.bassBoostStrength, presetIdx = presetIndex)
        persist()
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        runCatching {
            bassBoost?.let {
                if (it.strengthSupported) it.setStrength(clamped.toShort())
            }
        }
        refreshState(enabled = _state.value.enabled, bass = clamped, presetIdx = _state.value.currentPresetIndex)
        persist()
    }

    fun setTrebleBoost(levelMb: Int) {
        val eq = equalizer ?: return
        val numBands = eq.numberOfBands.toInt()
        if (numBands == 0) return
        val lastBand = (numBands - 1).toShort()
        setBandLevel(lastBand, levelMb.toShort())
    }

    fun resetFlat() {
        val eq = equalizer ?: return
        for (i in 0 until eq.numberOfBands.toInt()) {
            runCatching { eq.setBandLevel(i.toShort(), 0) }
        }
        runCatching {
            bassBoost?.let { if (it.strengthSupported) it.setStrength(0) }
        }
        refreshState(enabled = _state.value.enabled, bass = 0, presetIdx = -1)
        persist()
    }

    private fun refreshState(enabled: Boolean, bass: Int, presetIdx: Int) {
        val eq = equalizer ?: return
        val range = eq.bandLevelRange
        val minMb = range.getOrNull(0) ?: -1500
        val maxMb = range.getOrNull(1) ?: 1500
        val bands = (0 until eq.numberOfBands.toInt()).map { idx ->
            val shortIdx = idx.toShort()
            EqBandUi(
                index = shortIdx,
                centerFreqHz = eq.getCenterFreq(shortIdx) / 1000,
                minLevelMb = minMb,
                maxLevelMb = maxMb,
                levelMb = eq.getBandLevel(shortIdx),
            )
        }
        val presets = (0 until eq.numberOfPresets.toInt()).map { idx ->
            eq.getPresetName(idx.toShort())
        }
        val trebleMb = bands.lastOrNull()?.levelMb?.toInt() ?: 0
        _state.value = EqualizerState(
            enabled = enabled,
            isAvailable = true,
            bands = bands,
            presets = presets,
            currentPresetIndex = presetIdx,
            bassBoostStrength = bass,
            trebleBoostMb = trebleMb,
        )
    }

    private fun persist() {
        val st = _state.value
        val route = _currentAudioRoute.value
        scope.launch {
            prefs.saveEqualizer(
                enabled = st.enabled,
                bassStrength = st.bassBoostStrength,
                bandLevels = st.bands.map { it.levelMb },
            )
            val audioCfg = prefs.audioPlaybackConfig.first()
            if (audioCfg.autoEqProfileEnabled && st.isAvailable) {
                prefs.saveDeviceEqProfile(
                    DeviceEqProfile(
                        route = route,
                        enabled = st.enabled,
                        bassStrength = st.bassBoostStrength,
                        bandLevels = st.bands.map { it.levelMb },
                    ),
                )
            }
        }
    }

    private fun releaseSessionEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { loudnessEnhancer?.release() }
        runCatching { presetReverb?.release() }
        runCatching { dynamicsProcessing?.release() }
        equalizer = null
        bassBoost = null
        loudnessEnhancer = null
        presetReverb = null
        dynamicsProcessing = null
        currentSessionId = 0
    }

    fun release() {
        releaseSessionEffects()
        deviceCallback?.let { cb ->
            runCatching { audioManager?.unregisterAudioDeviceCallback(cb) }
        }
        deviceCallback = null
        audioManager = null
    }
}
