package app.orbitune.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.orbitune.data.model.AmbientSoundscapeState
import app.orbitune.data.model.AppIconVariant
import app.orbitune.data.model.AppThemeMode
import app.orbitune.data.model.AppearancePreset
import app.orbitune.data.model.AudioPlaybackConfig
import app.orbitune.data.model.AudioQuality
import app.orbitune.data.model.AudioRouteType
import app.orbitune.data.model.DeviceEqProfile
import app.orbitune.data.model.DynamicIslandConfig
import app.orbitune.data.model.DynamicIslandStyle
import app.orbitune.data.model.FloatingLyricsConfig
import app.orbitune.data.model.LandscapeLyricsSide
import app.orbitune.data.model.LyricsRenderEngine
import app.orbitune.data.model.NowPlayingConfig
import app.orbitune.data.model.NowPlayingCoverStyle
import app.orbitune.data.model.PlaybackEffectPreset
import app.orbitune.data.model.PlaybackSessionSnapshot
import app.orbitune.data.model.PlayerFontPreset
import app.orbitune.data.model.SeekBarStyle
import app.orbitune.data.model.ThemeAccentMode
import app.orbitune.data.model.TrackTagOverride
import app.orbitune.data.model.UserAccountState
import app.orbitune.data.model.WakeAlarmConfig
import app.orbitune.i18n.AppLanguage
import app.orbitune.overlay.IslandConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "orbitune_prefs")

class OrbiTunePreferences(private val context: Context) {
    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_ICON_VARIANT = stringPreferencesKey("app_icon_variant")
        val AUDIO_QUALITY = stringPreferencesKey("audio_quality")
        val AUDIO_WIFI_QUALITY = stringPreferencesKey("audio_wifi_quality")
        val AUDIO_CELL_QUALITY = stringPreferencesKey("audio_cell_quality")
        val AUDIO_CROSSFADE_SEC = intPreferencesKey("audio_crossfade_sec")
        val AUDIO_NORMALIZATION = booleanPreferencesKey("audio_normalization")
        val AUDIO_SMART_AUTOPLAY = booleanPreferencesKey("audio_smart_autoplay")
        val AUDIO_SPEED = floatPreferencesKey("audio_speed")
        val AUDIO_PITCH = floatPreferencesKey("audio_pitch")
        val AUDIO_REVERB = booleanPreferencesKey("audio_reverb")
        val AUDIO_SPATIAL_8D = booleanPreferencesKey("audio_spatial_8d")
        val AUDIO_EFFECT_PRESET = stringPreferencesKey("audio_effect_preset")
        val AUDIO_VOCAL_REDUCER = booleanPreferencesKey("audio_vocal_reducer")
        val AUDIO_SHAKE_SKIP = booleanPreferencesKey("audio_shake_skip")
        val AUDIO_VOLUME_SKIP = booleanPreferencesKey("audio_volume_skip")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val YT_COOKIE = stringPreferencesKey("yt_cookie")
        val ACCOUNT_NAME = stringPreferencesKey("account_name")
        val ACCOUNT_EMAIL = stringPreferencesKey("account_email")
        val ACCOUNT_AVATAR = stringPreferencesKey("account_avatar")
        val DI_ENABLED = booleanPreferencesKey("di_enabled")
        val DI_STYLE = stringPreferencesKey("di_style")
        val DI_SCALE = floatPreferencesKey("di_scale")
        val DI_FONT_COLOR = longPreferencesKey("di_font_color")
        val DI_ACCENT_COLOR = longPreferencesKey("di_accent_color")
        val DI_ACCENT_SECONDARY = longPreferencesKey("di_accent_secondary")
        val DI_MINI_LYRICS = booleanPreferencesKey("di_mini_lyrics")
        val DI_VINYL = booleanPreferencesKey("di_vinyl")
        val DI_SPECTRUM = booleanPreferencesKey("di_spectrum")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_BASS = intPreferencesKey("eq_bass")
        val EQ_BANDS_CSV = stringPreferencesKey("eq_bands_csv")
        val NP_SEEKBAR_STYLE = stringPreferencesKey("np_seekbar_style")
        val NP_FONT_PRESET = stringPreferencesKey("np_font_preset")
        val NP_FONT_WEIGHT = intPreferencesKey("np_font_weight")
        val NP_CUSTOM_FONT_PATH = stringPreferencesKey("np_custom_font_path")
        val NP_CUSTOM_FONT_NAME = stringPreferencesKey("np_custom_font_name")
        val NP_LANDSCAPE_LYRICS_SIDE = stringPreferencesKey("np_landscape_lyrics_side")
        val NP_BOTTOM_BLUR = booleanPreferencesKey("np_bottom_blur")
        val NP_MAIN_TEXT_SCALE = floatPreferencesKey("np_main_text_scale")
        val NP_LYRIC_TEXT_SCALE = floatPreferencesKey("np_lyric_text_scale")
        val NP_LYRICS_TRANSLATE = booleanPreferencesKey("np_lyrics_translate")
        val NP_LYRICS_TRANSLATE_LANG = stringPreferencesKey("np_lyrics_translate_lang")
        val NP_LYRICS_ROMANIZE = booleanPreferencesKey("np_lyrics_romanize")
        val NP_LYRICS_SYNC_OFFSET_MS = longPreferencesKey("np_lyrics_sync_offset_ms")
        val NP_LOCK_SCREEN_LYRICS = booleanPreferencesKey("np_lock_screen_lyrics")
        val NP_LOCK_SCREEN_FULL_MODE = booleanPreferencesKey("np_lock_screen_full_mode")
        val NP_COVER_STYLE = stringPreferencesKey("np_cover_style")
        val NP_LYRICS_RENDER_ENGINE = stringPreferencesKey("np_lyrics_render_engine")
        val NP_LYRICS_ZEN_AUTO_HIDE = booleanPreferencesKey("np_lyrics_zen_auto_hide")
        val NP_AMBIENT_MOTION = booleanPreferencesKey("np_ambient_motion")
        val NP_VISUALIZER_BACKDROP = booleanPreferencesKey("np_visualizer_backdrop")
        val NP_THEME_ACCENT_MODE = stringPreferencesKey("np_theme_accent_mode")
        val DI_AUVALYS_CONFIG_JSON = stringPreferencesKey("di_auvalys_config_json")
        val AUDIO_AUTO_EQ_PROFILE = booleanPreferencesKey("audio_auto_eq_profile")
        val DEVICE_EQ_PROFILES_JSON = stringPreferencesKey("device_eq_profiles_json")
        val TRACK_TAG_OVERRIDES_JSON = stringPreferencesKey("track_tag_overrides_json")
        val PER_TRACK_LYRICS_OFFSET_JSON = stringPreferencesKey("per_track_lyrics_offset_json")
        val LAST_SESSION_SNAPSHOT_JSON = stringPreferencesKey("last_session_snapshot_json")
        val AMBIENT_SOUNDSCAPE_JSON = stringPreferencesKey("ambient_soundscape_json")
        val NP_CUSTOM_WALLPAPER_URI = stringPreferencesKey("np_custom_wallpaper_uri")
        val NP_HAPTIC_BASS_PULSE = booleanPreferencesKey("np_haptic_bass_pulse")
        val AUDIO_SKIP_SILENCE = booleanPreferencesKey("audio_skip_silence")
        val AUDIO_LOUDNESS_LIMITER = booleanPreferencesKey("audio_loudness_limiter")
        val AUDIO_AUTOPLAY_BLUETOOTH = booleanPreferencesKey("audio_autoplay_bluetooth")
        val WAKE_ALARM_JSON = stringPreferencesKey("wake_alarm_json")
        val FLOATING_LYRICS_CONFIG_JSON = stringPreferencesKey("floating_lyrics_config_json")
    }

    private val islandJson = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    val onboardingCompleted: Flow<Boolean> =
        context.dataStore.data.map { it[Keys.ONBOARDING_DONE] ?: false }

    val themeMode: Flow<AppThemeMode> =
        context.dataStore.data.map { prefs ->
            runCatching {
                AppThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: AppThemeMode.WHITE.name)
            }.getOrDefault(AppThemeMode.WHITE)
        }

    val appIconVariant: Flow<AppIconVariant> =
        context.dataStore.data.map { prefs ->
            AppIconVariant.fromId(prefs[Keys.APP_ICON_VARIANT])
        }

    val audioQuality: Flow<AudioQuality> =
        context.dataStore.data.map { prefs ->
            runCatching {
                AudioQuality.valueOf(prefs[Keys.AUDIO_QUALITY] ?: AudioQuality.HIGH.name)
            }.getOrDefault(AudioQuality.HIGH)
        }

    val audioPlaybackConfig: Flow<AudioPlaybackConfig> =
        context.dataStore.data.map { prefs ->
            val legacyQuality = runCatching {
                AudioQuality.valueOf(prefs[Keys.AUDIO_QUALITY] ?: AudioQuality.HIGH.name)
            }.getOrDefault(AudioQuality.HIGH)
            AudioPlaybackConfig(
                wifiQuality = runCatching {
                    AudioQuality.valueOf(prefs[Keys.AUDIO_WIFI_QUALITY] ?: legacyQuality.name)
                }.getOrDefault(legacyQuality),
                cellularQuality = runCatching {
                    AudioQuality.valueOf(prefs[Keys.AUDIO_CELL_QUALITY] ?: AudioQuality.MEDIUM.name)
                }.getOrDefault(AudioQuality.MEDIUM),
                crossfadeSec = (prefs[Keys.AUDIO_CROSSFADE_SEC] ?: 0).coerceIn(0, 8),
                volumeNormalization = prefs[Keys.AUDIO_NORMALIZATION] ?: false,
                smartAutoplayEnabled = prefs[Keys.AUDIO_SMART_AUTOPLAY] ?: true,
                playbackSpeed = (prefs[Keys.AUDIO_SPEED] ?: 1.0f).coerceIn(0.50f, 2.00f),
                playbackPitch = (prefs[Keys.AUDIO_PITCH] ?: 1.0f).coerceIn(0.50f, 2.00f),
                reverbEnabled = prefs[Keys.AUDIO_REVERB] ?: false,
                spatial8dEnabled = prefs[Keys.AUDIO_SPATIAL_8D] ?: false,
                effectPreset = runCatching {
                    PlaybackEffectPreset.valueOf(
                        prefs[Keys.AUDIO_EFFECT_PRESET] ?: PlaybackEffectPreset.NORMAL.name,
                    )
                }.getOrDefault(PlaybackEffectPreset.NORMAL),
                vocalReducerEnabled = prefs[Keys.AUDIO_VOCAL_REDUCER] ?: false,
                shakeToSkipEnabled = prefs[Keys.AUDIO_SHAKE_SKIP] ?: false,
                volumeKeySkipEnabled = prefs[Keys.AUDIO_VOLUME_SKIP] ?: false,
                autoEqProfileEnabled = prefs[Keys.AUDIO_AUTO_EQ_PROFILE] ?: true,
                skipSilenceEnabled = prefs[Keys.AUDIO_SKIP_SILENCE] ?: false,
                loudnessLimiterEnabled = prefs[Keys.AUDIO_LOUDNESS_LIMITER] ?: false,
                autoPlayOnBluetoothConnect = prefs[Keys.AUDIO_AUTOPLAY_BLUETOOTH] ?: false,
            )
        }

    val floatingLyricsConfig: Flow<FloatingLyricsConfig> =
        context.dataStore.data.map { prefs ->
            val raw = prefs[Keys.FLOATING_LYRICS_CONFIG_JSON].orEmpty()
            if (raw.isBlank()) FloatingLyricsConfig()
            else runCatching { islandJson.decodeFromString<FloatingLyricsConfig>(raw) }
                .getOrDefault(FloatingLyricsConfig())
        }

    val wakeAlarmConfig: Flow<WakeAlarmConfig> =
        context.dataStore.data.map { prefs ->
            val raw = prefs[Keys.WAKE_ALARM_JSON].orEmpty()
            if (raw.isBlank()) WakeAlarmConfig()
            else runCatching { islandJson.decodeFromString<WakeAlarmConfig>(raw) }.getOrDefault(WakeAlarmConfig())
        }

    val trackTagOverrides: Flow<Map<String, TrackTagOverride>> =
        context.dataStore.data.map { prefs ->
            val raw = prefs[Keys.TRACK_TAG_OVERRIDES_JSON].orEmpty()
            if (raw.isBlank()) emptyMap()
            else runCatching { islandJson.decodeFromString<Map<String, TrackTagOverride>>(raw) }.getOrDefault(emptyMap())
        }

    val perTrackLyricOffsets: Flow<Map<String, Long>> =
        context.dataStore.data.map { prefs ->
            val raw = prefs[Keys.PER_TRACK_LYRICS_OFFSET_JSON].orEmpty()
            if (raw.isBlank()) emptyMap()
            else runCatching { islandJson.decodeFromString<Map<String, Long>>(raw) }.getOrDefault(emptyMap())
        }

    val ambientSoundscapeState: Flow<AmbientSoundscapeState> =
        context.dataStore.data.map { prefs ->
            val raw = prefs[Keys.AMBIENT_SOUNDSCAPE_JSON].orEmpty()
            if (raw.isBlank()) AmbientSoundscapeState()
            else runCatching { islandJson.decodeFromString<AmbientSoundscapeState>(raw) }.getOrDefault(AmbientSoundscapeState())
        }

    val appLanguage: Flow<AppLanguage> =
        context.dataStore.data.map { prefs ->
            AppLanguage.fromCode(prefs[Keys.APP_LANGUAGE])
        }

    val ytCookie: Flow<String?> =
        context.dataStore.data.map { it[Keys.YT_COOKIE]?.takeIf { c -> c.isNotBlank() } }

    val accountState: Flow<UserAccountState> =
        context.dataStore.data.map { prefs ->
            val cookie = prefs[Keys.YT_COOKIE]
            if (cookie.isNullOrBlank()) {
                UserAccountState(isLoggedIn = false)
            } else {
                UserAccountState(
                    isLoggedIn = true,
                    name = prefs[Keys.ACCOUNT_NAME].orEmpty(),
                    email = prefs[Keys.ACCOUNT_EMAIL].orEmpty(),
                    avatarUrl = prefs[Keys.ACCOUNT_AVATAR],
                )
            }
        }

    val dynamicIslandConfig: Flow<DynamicIslandConfig> =
        context.dataStore.data.map { prefs ->
            DynamicIslandConfig(
                enabled = prefs[Keys.DI_ENABLED] ?: true,
                style = runCatching {
                    DynamicIslandStyle.valueOf(
                        prefs[Keys.DI_STYLE] ?: DynamicIslandStyle.LIQUID_GLASS.name,
                    )
                }.getOrDefault(DynamicIslandStyle.LIQUID_GLASS),
                scale = (prefs[Keys.DI_SCALE] ?: 1.0f).coerceIn(0.8f, 1.3f),
                fontColorArgb = prefs[Keys.DI_FONT_COLOR] ?: 0xFFFFFFFFL,
                accentColorArgb = prefs[Keys.DI_ACCENT_COLOR] ?: 0xFF5A9DF8L,
                accentSecondaryArgb = prefs[Keys.DI_ACCENT_SECONDARY] ?: 0xFF9AC5FFL,
                showMiniLyrics = prefs[Keys.DI_MINI_LYRICS] ?: true,
                showVinylDisc = prefs[Keys.DI_VINYL] ?: true,
                showSpectrum = prefs[Keys.DI_SPECTRUM] ?: true,
            )
        }

    val islandConfig: Flow<IslandConfig> =
        context.dataStore.data.map { prefs ->
            val raw = prefs[Keys.DI_AUVALYS_CONFIG_JSON]
            val parsed = raw?.let {
                runCatching { islandJson.decodeFromString<IslandConfig>(it).restoreNaNs() }.getOrNull()
            }
            parsed ?: IslandConfig(enabled = prefs[Keys.DI_ENABLED] ?: true)
        }

    val eqSavedSettings: Flow<Triple<Boolean, Int, List<Short>>> =
        context.dataStore.data.map { prefs ->
            val enabled = prefs[Keys.EQ_ENABLED] ?: false
            val bass = prefs[Keys.EQ_BASS] ?: 0
            val bands = prefs[Keys.EQ_BANDS_CSV]
                ?.split(",")
                ?.mapNotNull { it.trim().toShortOrNull() }
                ?: emptyList()
            Triple(enabled, bass, bands)
        }

    val nowPlayingConfig: Flow<NowPlayingConfig> =
        context.dataStore.data.map { prefs ->
            NowPlayingConfig(
                seekBarStyle = runCatching {
                    SeekBarStyle.valueOf(
                        prefs[Keys.NP_SEEKBAR_STYLE] ?: SeekBarStyle.CLASSIC_CAPSULE.name,
                    )
                }.getOrDefault(SeekBarStyle.CLASSIC_CAPSULE),
                fontPreset = runCatching {
                    PlayerFontPreset.valueOf(
                        prefs[Keys.NP_FONT_PRESET] ?: PlayerFontPreset.SYSTEM_DEFAULT.name,
                    )
                }.getOrDefault(PlayerFontPreset.SYSTEM_DEFAULT),
                fontWeightLevel = (prefs[Keys.NP_FONT_WEIGHT] ?: 700).coerceIn(300, 800),
                customFontPath = prefs[Keys.NP_CUSTOM_FONT_PATH]?.takeIf { it.isNotBlank() },
                customFontName = prefs[Keys.NP_CUSTOM_FONT_NAME]?.takeIf { it.isNotBlank() },
                landscapeLyricsSide = runCatching {
                    LandscapeLyricsSide.valueOf(
                        prefs[Keys.NP_LANDSCAPE_LYRICS_SIDE] ?: LandscapeLyricsSide.RIGHT.name,
                    )
                }.getOrDefault(LandscapeLyricsSide.RIGHT),
                bottomBlurEnabled = prefs[Keys.NP_BOTTOM_BLUR] ?: true,
                mainTextScale = (prefs[Keys.NP_MAIN_TEXT_SCALE] ?: 1.0f).coerceIn(0.85f, 1.25f),
                lyricTextScale = (prefs[Keys.NP_LYRIC_TEXT_SCALE] ?: 1.0f).coerceIn(0.80f, 1.45f),
                lyricsTranslationEnabled = prefs[Keys.NP_LYRICS_TRANSLATE] ?: false,
                lyricsTranslationLang = prefs[Keys.NP_LYRICS_TRANSLATE_LANG]?.takeIf { it.isNotBlank() } ?: "id",
                lyricsRomanizationEnabled = prefs[Keys.NP_LYRICS_ROMANIZE] ?: false,
                lyricsSyncOffsetMs = (prefs[Keys.NP_LYRICS_SYNC_OFFSET_MS] ?: 0L).coerceIn(-2000L, 2000L),
                lockScreenLyricsEnabled = prefs[Keys.NP_LOCK_SCREEN_LYRICS] ?: false,
                lockScreenFullModeEnabled = prefs[Keys.NP_LOCK_SCREEN_FULL_MODE] ?: false,
                nowPlayingCoverStyle = runCatching {
                    NowPlayingCoverStyle.valueOf(
                        prefs[Keys.NP_COVER_STYLE] ?: NowPlayingCoverStyle.FULL_BLEED_TOP.name,
                    )
                }.getOrDefault(NowPlayingCoverStyle.FULL_BLEED_TOP),
                lyricsRenderEngine = runCatching {
                    LyricsRenderEngine.valueOf(
                        prefs[Keys.NP_LYRICS_RENDER_ENGINE] ?: LyricsRenderEngine.V2_WORD_BY_WORD.name,
                    )
                }.getOrDefault(LyricsRenderEngine.V2_WORD_BY_WORD),
                lyricsZenAutoHide = prefs[Keys.NP_LYRICS_ZEN_AUTO_HIDE] ?: true,
                ambientMotionEnabled = prefs[Keys.NP_AMBIENT_MOTION] ?: true,
                visualizerBackdropEnabled = prefs[Keys.NP_VISUALIZER_BACKDROP] ?: true,
                themeAccentMode = runCatching {
                    ThemeAccentMode.valueOf(
                        prefs[Keys.NP_THEME_ACCENT_MODE] ?: ThemeAccentMode.DYNAMIC_COVER.name,
                    )
                }.getOrDefault(ThemeAccentMode.DYNAMIC_COVER),
                customWallpaperUri = prefs[Keys.NP_CUSTOM_WALLPAPER_URI]?.takeIf { it.isNotBlank() },
                hapticBassPulseEnabled = prefs[Keys.NP_HAPTIC_BASS_PULSE] ?: false,
            )
        }

    suspend fun setOnboardingCompleted(done: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_DONE] = done }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAppIconVariant(variant: AppIconVariant) {
        context.dataStore.edit { it[Keys.APP_ICON_VARIANT] = variant.id }
    }

    suspend fun setAudioQuality(quality: AudioQuality) {
        context.dataStore.edit {
            it[Keys.AUDIO_QUALITY] = quality.name
            it[Keys.AUDIO_WIFI_QUALITY] = quality.name
        }
    }

    suspend fun updateAudioPlaybackConfig(config: AudioPlaybackConfig) {
        context.dataStore.edit {
            it[Keys.AUDIO_QUALITY] = config.wifiQuality.name
            it[Keys.AUDIO_WIFI_QUALITY] = config.wifiQuality.name
            it[Keys.AUDIO_CELL_QUALITY] = config.cellularQuality.name
            it[Keys.AUDIO_CROSSFADE_SEC] = config.crossfadeSec.coerceIn(0, 8)
            it[Keys.AUDIO_NORMALIZATION] = config.volumeNormalization
            it[Keys.AUDIO_SMART_AUTOPLAY] = config.smartAutoplayEnabled
            it[Keys.AUDIO_SPEED] = config.playbackSpeed.coerceIn(0.50f, 2.00f)
            it[Keys.AUDIO_PITCH] = config.playbackPitch.coerceIn(0.50f, 2.00f)
            it[Keys.AUDIO_REVERB] = config.reverbEnabled
            it[Keys.AUDIO_SPATIAL_8D] = config.spatial8dEnabled
            it[Keys.AUDIO_EFFECT_PRESET] = config.effectPreset.name
            it[Keys.AUDIO_VOCAL_REDUCER] = config.vocalReducerEnabled
            it[Keys.AUDIO_SHAKE_SKIP] = config.shakeToSkipEnabled
            it[Keys.AUDIO_VOLUME_SKIP] = config.volumeKeySkipEnabled
            it[Keys.AUDIO_AUTO_EQ_PROFILE] = config.autoEqProfileEnabled
            it[Keys.AUDIO_SKIP_SILENCE] = config.skipSilenceEnabled
            it[Keys.AUDIO_LOUDNESS_LIMITER] = config.loudnessLimiterEnabled
            it[Keys.AUDIO_AUTOPLAY_BLUETOOTH] = config.autoPlayOnBluetoothConnect
        }
    }

    suspend fun updateFloatingLyricsConfig(config: FloatingLyricsConfig) {
        val clamped = config.copy(
            fontScale = config.fontScale.coerceIn(0.75f, 1.60f),
            opacity = config.opacity.coerceIn(0, 100),
            maxWidthDp = config.maxWidthDp.coerceIn(200, 380),
            posXFraction = config.posXFraction.coerceIn(0f, 1f),
            posYFraction = config.posYFraction.coerceIn(0.02f, 0.92f),
        )
        context.dataStore.edit { prefs ->
            prefs[Keys.FLOATING_LYRICS_CONFIG_JSON] = islandJson.encodeToString(clamped)
        }
    }

    suspend fun updateFloatingLyricsConfig(transform: (FloatingLyricsConfig) -> FloatingLyricsConfig) {
        context.dataStore.edit { prefs ->
            val raw = prefs[Keys.FLOATING_LYRICS_CONFIG_JSON].orEmpty()
            val cur = if (raw.isBlank()) FloatingLyricsConfig()
            else runCatching { islandJson.decodeFromString<FloatingLyricsConfig>(raw) }.getOrDefault(FloatingLyricsConfig())
            val next = transform(cur)
            val clamped = next.copy(
                fontScale = next.fontScale.coerceIn(0.75f, 1.60f),
                opacity = next.opacity.coerceIn(0, 100),
                maxWidthDp = next.maxWidthDp.coerceIn(200, 380),
                posXFraction = next.posXFraction.coerceIn(0f, 1f),
                posYFraction = next.posYFraction.coerceIn(0.02f, 0.92f),
            )
            prefs[Keys.FLOATING_LYRICS_CONFIG_JSON] = islandJson.encodeToString(clamped)
        }
    }

    suspend fun resetFloatingLyricsPosition() {
        updateFloatingLyricsConfig { it.copy(posXFraction = 0.5f, posYFraction = 0.16f) }
    }

    suspend fun saveWakeAlarmConfig(config: WakeAlarmConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WAKE_ALARM_JSON] = islandJson.encodeToString(
                config.copy(
                    hour = config.hour.coerceIn(0, 23),
                    minute = config.minute.coerceIn(0, 59),
                    fadeInSec = config.fadeInSec.coerceIn(5, 60),
                ),
            )
        }
    }

    suspend fun getDeviceEqProfiles(): Map<AudioRouteType, DeviceEqProfile> {
        val raw = context.dataStore.data.first()[Keys.DEVICE_EQ_PROFILES_JSON].orEmpty()
        if (raw.isBlank()) return emptyMap()
        return runCatching { islandJson.decodeFromString<Map<AudioRouteType, DeviceEqProfile>>(raw) }
            .getOrDefault(emptyMap())
    }

    suspend fun saveDeviceEqProfile(profile: DeviceEqProfile) {
        context.dataStore.edit { prefs ->
            val raw = prefs[Keys.DEVICE_EQ_PROFILES_JSON].orEmpty()
            val cur = if (raw.isBlank()) mutableMapOf()
            else runCatching { islandJson.decodeFromString<Map<AudioRouteType, DeviceEqProfile>>(raw).toMutableMap() }
                .getOrDefault(mutableMapOf())
            cur[profile.route] = profile
            prefs[Keys.DEVICE_EQ_PROFILES_JSON] = islandJson.encodeToString(cur)
        }
    }

    suspend fun saveTrackTagOverride(override: TrackTagOverride) {
        context.dataStore.edit { prefs ->
            val raw = prefs[Keys.TRACK_TAG_OVERRIDES_JSON].orEmpty()
            val cur = if (raw.isBlank()) mutableMapOf()
            else runCatching { islandJson.decodeFromString<Map<String, TrackTagOverride>>(raw).toMutableMap() }
                .getOrDefault(mutableMapOf())
            if (override.customTitle.isNullOrBlank() &&
                override.customArtist.isNullOrBlank() &&
                override.customAlbum.isNullOrBlank() &&
                override.customArtworkUri.isNullOrBlank()
            ) {
                cur.remove(override.trackId)
            } else {
                cur[override.trackId] = override
            }
            prefs[Keys.TRACK_TAG_OVERRIDES_JSON] = islandJson.encodeToString(cur)
        }
    }

    suspend fun savePerTrackLyricOffset(trackId: String, offsetMs: Long) {
        context.dataStore.edit { prefs ->
            val raw = prefs[Keys.PER_TRACK_LYRICS_OFFSET_JSON].orEmpty()
            val cur = if (raw.isBlank()) mutableMapOf()
            else runCatching { islandJson.decodeFromString<Map<String, Long>>(raw).toMutableMap() }
                .getOrDefault(mutableMapOf())
            if (offsetMs == 0L) cur.remove(trackId) else cur[trackId] = offsetMs.coerceIn(-4000L, 4000L)
            prefs[Keys.PER_TRACK_LYRICS_OFFSET_JSON] = islandJson.encodeToString(cur)
        }
    }

    suspend fun saveLastSessionSnapshot(snapshot: PlaybackSessionSnapshot) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_SESSION_SNAPSHOT_JSON] = islandJson.encodeToString(snapshot)
        }
    }

    suspend fun getLastSessionSnapshot(): PlaybackSessionSnapshot? {
        val raw = context.dataStore.data.first()[Keys.LAST_SESSION_SNAPSHOT_JSON].orEmpty()
        if (raw.isBlank()) return null
        return runCatching { islandJson.decodeFromString<PlaybackSessionSnapshot>(raw) }.getOrNull()
    }

    suspend fun saveAmbientSoundscape(state: AmbientSoundscapeState) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AMBIENT_SOUNDSCAPE_JSON] = islandJson.encodeToString(state)
        }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.APP_LANGUAGE] = language.code }
    }

    suspend fun saveYouTubeAccount(
        cookie: String,
        name: String,
        email: String,
        avatarUrl: String?,
    ) {
        context.dataStore.edit {
            it[Keys.YT_COOKIE] = cookie
            it[Keys.ACCOUNT_NAME] = name
            it[Keys.ACCOUNT_EMAIL] = email
            if (avatarUrl != null) {
                it[Keys.ACCOUNT_AVATAR] = avatarUrl
            } else {
                it.remove(Keys.ACCOUNT_AVATAR)
            }
        }
    }

    suspend fun clearYouTubeAccount() {
        context.dataStore.edit {
            it.remove(Keys.YT_COOKIE)
            it.remove(Keys.ACCOUNT_NAME)
            it.remove(Keys.ACCOUNT_EMAIL)
            it.remove(Keys.ACCOUNT_AVATAR)
        }
    }

    suspend fun updateDynamicIslandConfig(config: DynamicIslandConfig) {
        context.dataStore.edit {
            it[Keys.DI_ENABLED] = config.enabled
            it[Keys.DI_STYLE] = config.style.name
            it[Keys.DI_SCALE] = config.scale.coerceIn(0.8f, 1.3f)
            it[Keys.DI_FONT_COLOR] = config.fontColorArgb
            it[Keys.DI_ACCENT_COLOR] = config.accentColorArgb
            it[Keys.DI_ACCENT_SECONDARY] = config.accentSecondaryArgb
            it[Keys.DI_MINI_LYRICS] = config.showMiniLyrics
            it[Keys.DI_VINYL] = config.showVinylDisc
            it[Keys.DI_SPECTRUM] = config.showSpectrum
        }
    }

    suspend fun updateIslandConfig(config: IslandConfig) {
        val clean = config.restoreNaNs()
        context.dataStore.edit {
            it[Keys.DI_ENABLED] = clean.enabled
            it[Keys.DI_AUVALYS_CONFIG_JSON] = islandJson.encodeToString(clean.sanitizeForJson())
        }
    }

    suspend fun updateIslandConfig(transform: (IslandConfig) -> IslandConfig) {
        context.dataStore.edit { prefs ->
            val raw = prefs[Keys.DI_AUVALYS_CONFIG_JSON]
            val current = raw?.let {
                runCatching { islandJson.decodeFromString<IslandConfig>(it).restoreNaNs() }.getOrNull()
            } ?: IslandConfig(enabled = prefs[Keys.DI_ENABLED] ?: true)
            val updated = transform(current).restoreNaNs()
            prefs[Keys.DI_ENABLED] = updated.enabled
            prefs[Keys.DI_AUVALYS_CONFIG_JSON] = islandJson.encodeToString(updated.sanitizeForJson())
        }
    }

    suspend fun resetIslandConfig(keepEnabled: Boolean = true) {
        updateIslandConfig { cur ->
            IslandConfig(enabled = if (keepEnabled) cur.enabled else true)
        }
    }

    suspend fun saveEqualizer(enabled: Boolean, bassStrength: Int, bandLevels: List<Short>) {
        context.dataStore.edit {
            it[Keys.EQ_ENABLED] = enabled
            it[Keys.EQ_BASS] = bassStrength
            it[Keys.EQ_BANDS_CSV] = bandLevels.joinToString(",")
        }
    }

    suspend fun updateNowPlayingConfig(config: NowPlayingConfig) {
        context.dataStore.edit {
            it[Keys.NP_SEEKBAR_STYLE] = config.seekBarStyle.name
            it[Keys.NP_FONT_PRESET] = config.fontPreset.name
            it[Keys.NP_FONT_WEIGHT] = config.fontWeightLevel.coerceIn(300, 800)
            if (!config.customFontPath.isNullOrBlank()) {
                it[Keys.NP_CUSTOM_FONT_PATH] = config.customFontPath
            } else {
                it.remove(Keys.NP_CUSTOM_FONT_PATH)
            }
            if (!config.customFontName.isNullOrBlank()) {
                it[Keys.NP_CUSTOM_FONT_NAME] = config.customFontName
            } else {
                it.remove(Keys.NP_CUSTOM_FONT_NAME)
            }
            it[Keys.NP_LANDSCAPE_LYRICS_SIDE] = config.landscapeLyricsSide.name
            it[Keys.NP_BOTTOM_BLUR] = config.bottomBlurEnabled
            it[Keys.NP_MAIN_TEXT_SCALE] = config.mainTextScale.coerceIn(0.85f, 1.25f)
            it[Keys.NP_LYRIC_TEXT_SCALE] = config.lyricTextScale.coerceIn(0.80f, 1.45f)
            it[Keys.NP_LYRICS_TRANSLATE] = config.lyricsTranslationEnabled
            it[Keys.NP_LYRICS_TRANSLATE_LANG] = config.lyricsTranslationLang.ifBlank { "id" }
            it[Keys.NP_LYRICS_ROMANIZE] = config.lyricsRomanizationEnabled
            it[Keys.NP_LYRICS_SYNC_OFFSET_MS] = config.lyricsSyncOffsetMs.coerceIn(-2000L, 2000L)
            it[Keys.NP_LOCK_SCREEN_LYRICS] = config.lockScreenLyricsEnabled
            it[Keys.NP_LOCK_SCREEN_FULL_MODE] = config.lockScreenFullModeEnabled
            it[Keys.NP_COVER_STYLE] = config.nowPlayingCoverStyle.name
            it[Keys.NP_LYRICS_RENDER_ENGINE] = config.lyricsRenderEngine.name
            it[Keys.NP_LYRICS_ZEN_AUTO_HIDE] = config.lyricsZenAutoHide
            it[Keys.NP_AMBIENT_MOTION] = config.ambientMotionEnabled
            it[Keys.NP_VISUALIZER_BACKDROP] = config.visualizerBackdropEnabled
            it[Keys.NP_THEME_ACCENT_MODE] = config.themeAccentMode.name
            if (!config.customWallpaperUri.isNullOrBlank()) {
                it[Keys.NP_CUSTOM_WALLPAPER_URI] = config.customWallpaperUri
            } else {
                it.remove(Keys.NP_CUSTOM_WALLPAPER_URI)
            }
            it[Keys.NP_HAPTIC_BASS_PULSE] = config.hapticBassPulseEnabled
        }
    }

    suspend fun applyAppearancePreset(preset: AppearancePreset, current: NowPlayingConfig) {
        when (preset) {
            AppearancePreset.MINIMAL_LIGHT -> {
                setThemeMode(AppThemeMode.WHITE)
                updateNowPlayingConfig(
                    current.copy(
                        seekBarStyle = SeekBarStyle.CLASSIC_CAPSULE,
                        fontPreset = PlayerFontPreset.SANSERIFFIC,
                        fontWeightLevel = 600,
                        nowPlayingCoverStyle = NowPlayingCoverStyle.FULL_BLEED_TOP,
                        bottomBlurEnabled = true,
                        mainTextScale = 1.0f,
                        lyricTextScale = 1.0f,
                    ),
                )
            }
            AppearancePreset.AMOLED_DARK -> {
                setThemeMode(AppThemeMode.AMOLED)
                updateNowPlayingConfig(
                    current.copy(
                        seekBarStyle = SeekBarStyle.NEON_GLOW,
                        fontPreset = PlayerFontPreset.SYSTEM_DEFAULT,
                        fontWeightLevel = 600,
                        nowPlayingCoverStyle = NowPlayingCoverStyle.FULL_BLEED_TOP,
                        bottomBlurEnabled = true,
                        mainTextScale = 1.0f,
                        lyricTextScale = 1.05f,
                    ),
                )
            }
            AppearancePreset.SERIF_CLASSIC -> {
                setThemeMode(AppThemeMode.DARK_ORIGINAL)
                updateNowPlayingConfig(
                    current.copy(
                        seekBarStyle = SeekBarStyle.CLASSIC_CAPSULE,
                        fontPreset = PlayerFontPreset.ROMAN_SERIF,
                        fontWeightLevel = 500,
                        nowPlayingCoverStyle = NowPlayingCoverStyle.FULL_BLEED_TOP,
                        bottomBlurEnabled = true,
                        mainTextScale = 1.0f,
                        lyricTextScale = 1.05f,
                    ),
                )
            }
            AppearancePreset.RESET_DEFAULT -> {
                setThemeMode(AppThemeMode.WHITE)
                updateNowPlayingConfig(NowPlayingConfig())
            }
        }
    }
}
