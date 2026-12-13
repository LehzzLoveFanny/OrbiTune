package app.orbitune.data.model

import com.lehzz.lyrics.LyricsFormat
import com.maxrave.kotlinytmusicscraper.models.AlbumItem
import com.maxrave.kotlinytmusicscraper.models.ArtistItem
import com.maxrave.kotlinytmusicscraper.models.PlaylistItem
import com.maxrave.kotlinytmusicscraper.models.SongItem
import com.maxrave.kotlinytmusicscraper.models.VideoItem
import com.maxrave.kotlinytmusicscraper.models.YTItem
import kotlinx.serialization.Serializable

@Serializable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val artistId: String? = null,
    val album: String? = null,
    val albumId: String? = null,
    val durationSec: Int = 0,
    val thumbnailUrl: String = "",
    val isLocal: Boolean = false,
    val localUri: String? = null,
) {
    val shareLink: String
        get() = if (isLocal) title else "https://music.youtube.com/watch?v=$id"
}

private val GOOGLE_THUMB_RESIZE_REGEX = Regex("""=w\d+-h\d+[^\s"'&]*""")
private val GOOGLE_THUMB_S_REGEX = Regex("""=s\d+(-c)?[^\s"'&]*""")

fun highResArtworkUrl(raw: String, size: Int = 1080): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return trimmed
    val target = "=w$size-h$size-l90-rj"
    return when {
        trimmed.contains("googleusercontent.com") || trimmed.contains("yt3.ggpht.com") -> {
            when {
                GOOGLE_THUMB_RESIZE_REGEX.containsMatchIn(trimmed) ->
                    trimmed.replace(GOOGLE_THUMB_RESIZE_REGEX, target)
                GOOGLE_THUMB_S_REGEX.containsMatchIn(trimmed) ->
                    trimmed.replace(GOOGLE_THUMB_S_REGEX, target)
                else -> trimmed
            }
        }
        trimmed.contains("i.ytimg.com/vi/") && trimmed.endsWith("/hqdefault.jpg") ->
            trimmed.replace("/hqdefault.jpg", "/sddefault.jpg")
        else -> trimmed
    }
}

fun SongItem.toTrack(): Track =
    Track(
        id = id,
        title = title,
        artist = artists.joinToString(", ") { it.name }.ifBlank { "Unknown Artist" },
        artistId = artists.firstOrNull { !it.id.isNullOrBlank() }?.id,
        album = album?.name,
        albumId = album?.id?.takeIf { it.isNotBlank() },
        durationSec = duration ?: 0,
        thumbnailUrl = thumbnail,
    )

fun VideoItem.toTrack(): Track =
    Track(
        id = id,
        title = title,
        artist = artists.joinToString(", ") { it.name }.ifBlank { "Unknown Artist" },
        artistId = artists.firstOrNull { !it.id.isNullOrBlank() }?.id,
        album = album?.name,
        albumId = album?.id?.takeIf { it.isNotBlank() },
        durationSec = duration ?: 0,
        thumbnailUrl = thumbnail,
    )

fun YTItem.toTrackOrNull(): Track? =
    when (this) {
        is SongItem -> toTrack()
        is VideoItem -> toTrack()
        else -> null
    }

enum class AppThemeMode(val label: String, val subtitle: String) {
    WHITE("White", "Terang bersih ala iOS 26"),
    CHARCOAL("Hitam Abu", "Hitam keabu-abuan lembut"),
    DARK_ORIGINAL("Hitam Original", "Gelap klasik kontras seimbang"),
    AMOLED("Hitam AMOLED", "Hitam pekat hemat layar OLED"),
}

enum class AppIconVariant(
    val id: String,
    val aliasClassName: String,
    val backgroundColorArgb: Long,
    val isLightBackground: Boolean,
) {
    DEFAULT("default", "app.orbitune.MainActivityDefault", 0xFF000000L, false),
    LIGHT_MODE("light_mode", "app.orbitune.MainActivityLight", 0xFFFFFFFFL, true),
    ESPRESSO("espresso", "app.orbitune.MainActivityEspresso", 0xFFF7F6F1L, true),
    COBALT("cobalt", "app.orbitune.MainActivityCobalt", 0xFF2965FCL, false),
    MATCHA("matcha", "app.orbitune.MainActivityMatcha", 0xFFB6FACCL, true),
    ARCTIC_ICE("arctic_ice", "app.orbitune.MainActivityArcticIce", 0xFF01040FL, false),
    LIQUID_CHROME("liquid_chrome", "app.orbitune.MainActivityLiquidChrome", 0xFF080A0DL, false),
    CRIMSON("crimson", "app.orbitune.MainActivityCrimson", 0xFF000000L, false),
    SUNSET("sunset", "app.orbitune.MainActivitySunset", 0xFF0A010BL, false),
    MATRIX("matrix", "app.orbitune.MainActivityMatrix", 0xFF000000L, false),
    OBSIDIAN_GOLD("obsidian_gold", "app.orbitune.MainActivityObsidianGold", 0xFF000000L, false),
    CYBER_NEON("cyber_neon", "app.orbitune.MainActivityCyberNeon", 0xFF010000L, false),
    ;

    companion object {
        fun fromId(raw: String?): AppIconVariant =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: DEFAULT
    }
}

enum class AudioQuality(val label: String, val description: String) {
    LOW("Rendah (~64 kbps)", "Hemat kuota, loading cepat"),
    MEDIUM("Sedang (~128 kbps)", "Seimbang untuk streaming harian"),
    HIGH("Tinggi (Maksimal)", "Kualitas audio terbaik yang tersedia"),
}

enum class DynamicIslandStyle(val label: String) {
    IOS_CLASSIC("iOS Klasik"),
    GRADIENT_DUO("Gradien 2 Warna"),
    LIQUID_GLASS("Liquid Glass"),
    VINYL_NEON("Vinyl Neon"),
}

@Serializable
data class DynamicIslandConfig(
    val enabled: Boolean = true,
    val style: DynamicIslandStyle = DynamicIslandStyle.LIQUID_GLASS,
    val scale: Float = 1.0f,
    val fontColorArgb: Long = 0xFFFFFFFFL,
    val accentColorArgb: Long = 0xFF5A9DF8L,
    val accentSecondaryArgb: Long = 0xFF9AC5FFL,
    val showMiniLyrics: Boolean = true,
    val showVinylDisc: Boolean = true,
    val showSpectrum: Boolean = true,
)

enum class RepeatMode {
    OFF,
    ALL,
    ONE,
}

enum class SeekBarStyle {
    CLASSIC_CAPSULE,
    WAVEFORM_BARS,
    NEON_GLOW,
    SEGMENTED_DOTS,
}

enum class PlayerFontPreset(
    val resKey: String?,
    val defaultDisplayName: String,
    val isSerifFamily: Boolean,
) {
    SYSTEM_DEFAULT(null, "Default", false),
    SANSERIFFIC("sanseriffic", "Sanseriffic", false),
    ROMAN_SERIF("roman_serif", "Roman Serif", true),
    NEGARA_SERIF("negara_serif", "Negara Serif", true),
    TRUEBO_SERIF("truebo_serif", "Truebo Serif", true),
    URSA_SERIF("ursa_serif", "Ursa Serif", true),
    CUSTOM(null, "Custom", false),
}

enum class LandscapeLyricsSide {
    LEFT,
    RIGHT,
}

enum class NowPlayingCoverStyle {
    FULL_BLEED_TOP,
    CLASSIC_CARD,
    VINYL_DISC,
}

enum class AppearancePreset {
    MINIMAL_LIGHT,
    AMOLED_DARK,
    SERIF_CLASSIC,
    RESET_DEFAULT,
}

enum class LyricsRenderEngine {
    CLASSIC,
    V2_WORD_BY_WORD,
    ENHANCED_GLOW,
}

enum class PlaybackEffectPreset {
    NORMAL,
    SLOWED_REVERB,
    NIGHTCORE,
    SPATIAL_8D,
    CUSTOM,
}

enum class ThemeAccentMode {
    DYNAMIC_COVER,
    LIQUID_SILVER,
    MIDNIGHT_ORBIT,
    NEON_AURORA,
}

enum class AudioRouteType {
    SPEAKER,
    WIRED,
    BLUETOOTH,
}

@Serializable
data class DeviceEqProfile(
    val route: AudioRouteType,
    val enabled: Boolean = false,
    val bassStrength: Int = 0,
    val bandLevels: List<Short> = emptyList(),
)

@Serializable
data class TrackTagOverride(
    val trackId: String,
    val customTitle: String? = null,
    val customArtist: String? = null,
    val customAlbum: String? = null,
    val customArtworkUri: String? = null,
)

@Serializable
data class PlaybackSessionSnapshot(
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val positionMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val savedAtMs: Long = 0L,
)

@Serializable
data class AmbientSoundscapeState(
    val enabled: Boolean = false,
    val rainLevel: Float = 0.45f,
    val wavesLevel: Float = 0f,
    val vinylLevel: Float = 0.25f,
    val cafeLevel: Float = 0f,
    val masterVolume: Float = 0.70f,
)

@Serializable
data class SongMoment(
    val id: Long = 0L,
    val trackId: String,
    val timestampMs: Long,
    val label: String,
    val createdAt: Long = 0L,
)

@Serializable
data class NowPlayingConfig(
    val seekBarStyle: SeekBarStyle = SeekBarStyle.CLASSIC_CAPSULE,
    val fontPreset: PlayerFontPreset = PlayerFontPreset.SYSTEM_DEFAULT,
    val fontWeightLevel: Int = 700,
    val customFontPath: String? = null,
    val customFontName: String? = null,
    val landscapeLyricsSide: LandscapeLyricsSide = LandscapeLyricsSide.RIGHT,
    val bottomBlurEnabled: Boolean = true,
    val mainTextScale: Float = 1.0f,
    val lyricTextScale: Float = 1.0f,
    val lyricsTranslationEnabled: Boolean = false,
    val lyricsTranslationLang: String = "id",
    val lyricsRomanizationEnabled: Boolean = false,
    val lyricsSyncOffsetMs: Long = 0L,
    val lockScreenLyricsEnabled: Boolean = false,
    val lockScreenFullModeEnabled: Boolean = false,
    val nowPlayingCoverStyle: NowPlayingCoverStyle = NowPlayingCoverStyle.FULL_BLEED_TOP,
    val lyricsRenderEngine: LyricsRenderEngine = LyricsRenderEngine.V2_WORD_BY_WORD,
    val lyricsZenAutoHide: Boolean = true,
    val ambientMotionEnabled: Boolean = true,
    val visualizerBackdropEnabled: Boolean = true,
    val themeAccentMode: ThemeAccentMode = ThemeAccentMode.DYNAMIC_COVER,
    val customWallpaperUri: String? = null,
    val hapticBassPulseEnabled: Boolean = false,
)

@Serializable
data class AudioPlaybackConfig(
    val wifiQuality: AudioQuality = AudioQuality.HIGH,
    val cellularQuality: AudioQuality = AudioQuality.MEDIUM,
    val crossfadeSec: Int = 0,
    val volumeNormalization: Boolean = false,
    val smartAutoplayEnabled: Boolean = true,
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    val reverbEnabled: Boolean = false,
    val spatial8dEnabled: Boolean = false,
    val effectPreset: PlaybackEffectPreset = PlaybackEffectPreset.NORMAL,
    val vocalReducerEnabled: Boolean = false,
    val shakeToSkipEnabled: Boolean = false,
    val volumeKeySkipEnabled: Boolean = false,
    val autoEqProfileEnabled: Boolean = true,
    val skipSilenceEnabled: Boolean = false,
    val loudnessLimiterEnabled: Boolean = false,
    val autoPlayOnBluetoothConnect: Boolean = false,
)

enum class FloatingLyricsBgStyle {
    DARK_GLASS,
    LIGHT_GLASS,
    ULTRA_CLEAR,
    ACCENT_TINT,
}

enum class FloatingLyricsAlign {
    LEFT,
    CENTER,
    RIGHT,
}

@Serializable
data class FloatingLyricsConfig(
    val enabled: Boolean = false,
    val locked: Boolean = false,
    val showInsideApp: Boolean = false,
    val fontScale: Float = 1.0f,
    val bgStyle: FloatingLyricsBgStyle = FloatingLyricsBgStyle.DARK_GLASS,
    val opacity: Int = 84,
    val textColorArgb: Long = 0xFFFFFFFFL,
    val accentColorArgb: Long = 0xFF5D9CFFL,
    val maxWidthDp: Int = 300,
    val align: FloatingLyricsAlign = FloatingLyricsAlign.CENTER,
    val showNextLine: Boolean = true,
    val showTranslation: Boolean = true,
    val showRomanization: Boolean = true,
    val posXFraction: Float = 0.5f,
    val posYFraction: Float = 0.16f,
)

@Serializable
data class FollowedArtist(
    val artistId: String,
    val name: String,
    val thumbnailUrl: String = "",
    val subscribers: String? = null,
    val followedAt: Long = System.currentTimeMillis(),
)

@Serializable
data class WakeAlarmConfig(
    val enabled: Boolean = false,
    val hour: Int = 7,
    val minute: Int = 0,
    val fadeInSec: Int = 30,
)

data class HomeShelf(
    val title: String,
    val items: List<YTItem>,
)

data class ChartSummary(
    val id: String,
    val name: String,
    val country: String,
    val description: String,
    val playlistId: String,
)

data class HomeFeed(
    val mixedForYou: List<HomeShelf> = emptyList(),
    val newReleases: List<AlbumItem> = emptyList(),
    val newMusicVideos: List<VideoItem> = emptyList(),
    val charts: List<ChartSummary> = emptyList(),
    val moodCategories: List<com.maxrave.kotlinytmusicscraper.pages.MoodAndGenres> = emptyList(),
    val error: String? = null,
)

data class LyricLineUi(
    val startMs: Long,
    val text: String,
    val words: List<LyricsFormat.WordTiming> = emptyList(),
    val translatedText: String? = null,
    val romanizedText: String? = null,
    val endMs: Long = 0L,
    val isInstrumental: Boolean = false,
    val singers: List<String> = emptyList(),
    val alignment: Int = 0, // 0 = Start (Vocal 1), 1 = End (Vocal 2), 2 = Center (Chorus/All)
)

data class LyricsState(
    val trackId: String? = null,
    val isLoading: Boolean = false,
    val isTranslating: Boolean = false,
    val translationLang: String? = null,
    val lines: List<LyricLineUi> = emptyList(),
    val hasWordTimings: Boolean = false,
    val plainFallback: String? = null,
    val activeLineIndex: Int = -1,
    val activeWordIndex: Int = -1,
    val providerName: String? = null,
    val isSearchingManual: Boolean = false,
    val manualSearchError: String? = null,
)

data class TopTrackStat(
    val trackId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val playCount: Int,
    val totalMs: Long,
)

data class TopArtistStat(
    val artist: String,
    val playCount: Int,
    val totalMs: Long,
    val thumbnailUrl: String,
)

data class DailyListeningStat(
    val dayKey: String,
    val label: String,
    val totalMs: Long,
    val playCount: Int,
)

data class RecapUiState(
    val totalListeningMs: Long = 0L,
    val totalPlays: Int = 0,
    val uniqueTracks: Int = 0,
    val activeDaysStreak: Int = 0,
    val topTracks: List<TopTrackStat> = emptyList(),
    val topArtists: List<TopArtistStat> = emptyList(),
    val weeklyBreakdown: List<DailyListeningStat> = emptyList(),
)

data class SleepTimerState(
    val isActive: Boolean = false,
    val remainingMillis: Long = 0L,
    val finishCurrentSong: Boolean = false,
)

data class EqBandUi(
    val index: Short,
    val centerFreqHz: Int,
    val minLevelMb: Short,
    val maxLevelMb: Short,
    val levelMb: Short,
)

data class EqualizerState(
    val enabled: Boolean = false,
    val isAvailable: Boolean = false,
    val bands: List<EqBandUi> = emptyList(),
    val presets: List<String> = emptyList(),
    val currentPresetIndex: Int = -1,
    val bassBoostStrength: Int = 0, // 0..1000
    val trebleBoostMb: Int = 0,
)

data class UserAccountState(
    val isLoggedIn: Boolean = false,
    val name: String = "Tamu",
    val email: String = "Mode Tamu Aktif",
    val avatarUrl: String? = null,
)

data class DownloadTaskState(
    val videoId: String,
    val title: String,
    val artist: String,
    val progress: Float, // 0f..1f or -1f indeterminate
    val isFailed: Boolean = false,
    val errorMessage: String? = null,
)

data class PlaylistUi(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val trackCount: Int,
    val coverUrl: String?,
)

@Serializable
data class BackupPlaylist(
    val name: String,
    val createdAt: Long,
    val tracks: List<Track>,
)

@Serializable
data class OrbiTuneBackup(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val favorites: List<Track> = emptyList(),
    val history: List<Track> = emptyList(),
    val playlists: List<BackupPlaylist> = emptyList(),
    val searchHistory: List<String> = emptyList(),
    val followedArtists: List<FollowedArtist> = emptyList(),
)

sealed class BrowseTarget {
    data class Album(val item: AlbumItem) : BrowseTarget()
    data class Artist(val item: ArtistItem) : BrowseTarget()
    data class Playlist(val item: PlaylistItem) : BrowseTarget()
}
