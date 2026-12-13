package app.orbitune

import app.orbitune.core.LyricsTranslator
import app.orbitune.core.YouTubeClientManager
import app.orbitune.data.db.LibraryRepository
import app.orbitune.data.db.ListeningStatEntity
import app.orbitune.data.model.AmbientSoundscapeState
import app.orbitune.data.model.AppIconVariant
import app.orbitune.data.model.AudioPlaybackConfig
import app.orbitune.data.model.AudioQuality
import app.orbitune.data.model.AudioRouteType
import app.orbitune.data.model.BackupPlaylist
import app.orbitune.data.model.DeviceEqProfile
import app.orbitune.data.model.FloatingLyricsAlign
import app.orbitune.data.model.FloatingLyricsBgStyle
import app.orbitune.data.model.FloatingLyricsConfig
import app.orbitune.data.model.LandscapeLyricsSide
import app.orbitune.data.model.LyricLineUi
import app.orbitune.data.model.LyricsRenderEngine
import app.orbitune.data.model.NowPlayingConfig
import app.orbitune.data.model.NowPlayingCoverStyle
import app.orbitune.data.model.OrbiTuneBackup
import app.orbitune.data.model.PlaybackEffectPreset
import app.orbitune.data.model.PlaybackSessionSnapshot
import app.orbitune.data.model.PlayerFontPreset
import app.orbitune.data.model.RepeatMode
import app.orbitune.data.model.SeekBarStyle
import app.orbitune.data.model.SleepTimerState
import app.orbitune.data.model.SongMoment
import app.orbitune.data.model.ThemeAccentMode
import app.orbitune.data.model.Track
import app.orbitune.data.model.TrackTagOverride
import app.orbitune.data.model.WakeAlarmConfig
import app.orbitune.data.model.highResArtworkUrl
import app.orbitune.i18n.AppLanguage
import app.orbitune.i18n.formatLocalized
import app.orbitune.i18n.stringsFor
import app.orbitune.lyrics.OrbiTuneChords
import app.orbitune.lyrics.OrbiTuneLyricsParser
import app.orbitune.overlay.IslandConfig
import app.orbitune.overlay.IslandPreset
import app.orbitune.overlay.IslandStyle
import app.orbitune.overlay.Spring
import app.orbitune.playback.PlaybackManager
import app.orbitune.playback.PlayerUiState
import app.orbitune.playback.WakeAlarmReceiver
import app.orbitune.ui.components.BpmMetronomeHelper
import app.orbitune.ui.components.OrbiTuneLetterKind
import app.orbitune.ui.components.OrbiTuneLyricsClock
import app.orbitune.ui.components.OrbiTuneScrollGlide
import app.orbitune.ui.components.buildOrbiTuneLetterPlan
import app.orbitune.ui.components.computeLineFilledChars
import app.orbitune.ui.components.formatDuration
import app.orbitune.ui.components.formatMillis
import com.lehzz.lyrics.LyricsEngine
import com.lehzz.lyrics.LyricsFormat
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OrbiTuneUnitTest {
    @Test
    fun durationFormatting_isAccurate() {
        assertEquals("--:--", formatDuration(0))
        assertEquals("3:05", formatDuration(185))
        assertEquals("2:05", formatMillis(125_000L))
    }

    @Test
    fun trackShareLink_usesYoutubeMusicWatchUrlForOnlineTracks() {
        val online = Track(id = "dQw4w9WgXcQ", title = "Song", artist = "Artist")
        val local = Track(id = "local_1", title = "Local Track", artist = "Artist", isLocal = true)

        assertEquals("https://music.youtube.com/watch?v=dQw4w9WgXcQ", online.shareLink)
        assertEquals("Local Track", local.shareLink)
    }

    @Test
    fun backupSerialization_roundTripsCleanly() {
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val track = Track(id = "vid1", title = "Orbit", artist = "Luna", durationSec = 210)
        val original = OrbiTuneBackup(
            exportedAt = 1_700_000_000_000L,
            favorites = listOf(track),
            history = listOf(track),
            playlists = listOf(BackupPlaylist(name = "Night Drive", createdAt = 1234L, tracks = listOf(track))),
            searchHistory = listOf("lofi"),
        )
        val decoded = json.decodeFromString<OrbiTuneBackup>(json.encodeToString(original))
        assertEquals(original, decoded)
    }

    @Test
    fun nowPlayingAndAudioConfigs_serializationAndPresetSlots_areValid() {
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val config = NowPlayingConfig(
            seekBarStyle = SeekBarStyle.WAVEFORM_BARS,
            fontPreset = PlayerFontPreset.ROMAN_SERIF,
            fontWeightLevel = 700,
            customFontPath = "/data/user/0/app.orbitune/files/custom_fonts/test.otf",
            customFontName = "TestFont",
            landscapeLyricsSide = LandscapeLyricsSide.LEFT,
            bottomBlurEnabled = true,
            mainTextScale = 1.15f,
            lyricTextScale = 1.25f,
            lyricsTranslationEnabled = true,
            lyricsTranslationLang = "id",
            lyricsRomanizationEnabled = true,
            lyricsSyncOffsetMs = -500L,
            lockScreenLyricsEnabled = true,
            lockScreenFullModeEnabled = true,
            nowPlayingCoverStyle = NowPlayingCoverStyle.FULL_BLEED_TOP,
            ambientMotionEnabled = true,
            visualizerBackdropEnabled = true,
            themeAccentMode = ThemeAccentMode.MIDNIGHT_ORBIT,
        )
        val decoded = json.decodeFromString<NowPlayingConfig>(json.encodeToString(config))
        assertEquals(config, decoded)

        val audioCfg = AudioPlaybackConfig(
            wifiQuality = AudioQuality.HIGH,
            cellularQuality = AudioQuality.LOW,
            crossfadeSec = 4,
            volumeNormalization = true,
            smartAutoplayEnabled = false,
            playbackSpeed = 0.85f,
            playbackPitch = 0.88f,
            reverbEnabled = true,
            spatial8dEnabled = true,
            effectPreset = PlaybackEffectPreset.SLOWED_REVERB,
            vocalReducerEnabled = true,
            shakeToSkipEnabled = true,
            volumeKeySkipEnabled = true,
        )
        val decodedAudio = json.decodeFromString<AudioPlaybackConfig>(json.encodeToString(audioCfg))
        assertEquals(audioCfg, decodedAudio)

        val moment = SongMoment(
            id = 42L,
            trackId = "t1",
            timestampMs = 64_000L,
            label = "Reff pecah",
            createdAt = 1_700_000_000_000L,
        )
        assertEquals(moment, json.decodeFromString<SongMoment>(json.encodeToString(moment)))

        val expectedBuiltins = listOf("Sanseriffic", "Roman Serif", "Negara Serif", "Truebo Serif", "Ursa Serif")
        val builtinLabels = PlayerFontPreset.entries.map { it.defaultDisplayName }
        expectedBuiltins.forEach { name ->
            assertTrue("Missing built-in preset $name", name in builtinLabels)
        }
    }

    @Test
    fun computeRecapState_aggregatesTotalsStreakAndWeeklyBreakdown() {
        val today = LocalDate.of(2026, 5, 10)
        val rows = listOf(
            ListeningStatEntity(
                trackId = "t1",
                dayKey = today.toString(),
                title = "About You",
                artist = "The 1975",
                thumbnailUrl = "",
                durationListenedMs = 300_000L,
                playCount = 2,
                lastPlayedAt = 200L,
            ),
            ListeningStatEntity(
                trackId = "t1",
                dayKey = today.minusDays(1).toString(),
                title = "About You",
                artist = "The 1975",
                thumbnailUrl = "",
                durationListenedMs = 150_000L,
                playCount = 1,
                lastPlayedAt = 100L,
            ),
            ListeningStatEntity(
                trackId = "t2",
                dayKey = today.minusDays(2).toString(),
                title = "Viva La Vida",
                artist = "Coldplay",
                thumbnailUrl = "",
                durationListenedMs = 200_000L,
                playCount = 1,
                lastPlayedAt = 50L,
            ),
        )
        val recap = LibraryRepository.computeRecapState(rows, today = today)
        assertEquals(650_000L, recap.totalListeningMs)
        assertEquals(4, recap.totalPlays)
        assertEquals(2, recap.uniqueTracks)
        assertEquals(3, recap.activeDaysStreak)
        assertEquals("t1", recap.topTracks.first().trackId)
        assertEquals("The 1975", recap.topArtists.first().artist)
        assertEquals(7, recap.weeklyBreakdown.size)
        assertEquals(300_000L, recap.weeklyBreakdown.last().totalMs)
    }

    @Test
    fun localRomanization_handlesKoreanAndJapaneseAndSkipsLatin() {
        val ko = LyricsTranslator.romanizeLocallyIfNonLatin("사랑해")
        assertTrue(!ko.isNullOrBlank())
        assertTrue(ko!!.all { it.code < 128 })

        val ja = LyricsTranslator.romanizeLocallyIfNonLatin("ありがとう")
        assertEquals("arigatou", ja)

        assertNull(LyricsTranslator.romanizeLocallyIfNonLatin("Do you think I have forgotten?"))
    }

    @Test
    fun lyricsEngine_parsesEnhancedAndPlainLrc() {
        val enhancedLrc = "[00:12.00]<00:12.00>Hello <00:12.50>world"
        assertTrue(LyricsEngine.hasWordTimings(enhancedLrc))
        val lines = LyricsEngine.parseLines(enhancedLrc)
        assertEquals(1, lines.size)
        val words = LyricsEngine.wordTimings(enhancedLrc)
        assertEquals(1, words.size)
        assertEquals(2, words[12_000L]?.size)
    }

    @Test
    fun appLanguages_all18ProvideCompleteNonBlankTranslationsAndValidFormats() {
        assertEquals(18, AppLanguage.entries.size)
        AppLanguage.entries.forEach { lang ->
            assertEquals(lang, AppLanguage.fromCode(lang.code))
            val s = stringsFor(lang)
            assertTrue(s.navHome.isNotBlank())
            assertTrue(s.settingsTitle.isNotBlank())
            assertTrue(s.settingsCategoryLanguage.isNotBlank())
            assertTrue(s.settingsCategoryLyrics.isNotBlank())
            assertTrue(s.diOutsideEnabledTitle.isNotBlank())
            assertTrue(s.errorPlayAudio.isNotBlank())
            assertTrue(s.customizePlayerTitle.isNotBlank())
            assertTrue(s.seekBarStyleTitle.isNotBlank())
            assertTrue(s.fontPreviewSample.isNotBlank())
            assertTrue(s.textWeightTitle.isNotBlank())
            assertTrue(s.landscapeLyricsSideTitle.isNotBlank())
            assertTrue(s.bottomBlurTitle.isNotBlank())
            assertTrue(s.mainTextSizeTitle.isNotBlank())
            assertTrue(s.lyricTextSizeTitle.isNotBlank())
            assertTrue(s.wifiQualityTitle.isNotBlank())
            assertTrue(s.cellularQualityTitle.isNotBlank())
            assertTrue(s.shareLyricCard.isNotBlank())
            assertTrue(s.recapTitle.isNotBlank())
            assertTrue(s.notifShuffle.isNotBlank())
            assertTrue(s.notifRepeat.isNotBlank())
            assertTrue(s.notifFavorite.isNotBlank())
            assertTrue(s.lyricsEngineTitle.isNotBlank())
            assertTrue(s.searchLyricsTitle.isNotBlank())
            assertTrue(s.shareCardStyleTitle.isNotBlank())
            assertTrue(s.lyricsZenAutoHideTitle.isNotBlank())
            assertTrue(s.audioEffectsTitle.isNotBlank())
            assertTrue(s.abLoopTitle.isNotBlank())
            assertTrue(s.drivingModeTitle.isNotBlank())
            assertTrue(s.lockScreenFullModeTitle.isNotBlank())
            assertTrue(s.smartAutoplayTitle.isNotBlank())
            assertTrue(s.karaokeModeTitle.isNotBlank())
            assertTrue(s.ambientMotionTitle.isNotBlank())
            assertTrue(s.visualizerBackdropTitle.isNotBlank())
            assertTrue(s.themeAccentLockTitle.isNotBlank())
            assertTrue(s.shakeToSkipTitle.isNotBlank())
            assertTrue(s.volumeKeySkipTitle.isNotBlank())
            assertTrue(s.momentsAddAction.isNotBlank())
            assertTrue(s.vibeQuickTitle.isNotBlank())
            assertTrue(s.shareAspectCard.isNotBlank())
            assertTrue(s.shareAspectPoster.isNotBlank())
            assertTrue(s.addedToQueueToast.isNotBlank())
            assertTrue(s.coverStyleVinylDisc.isNotBlank())
            assertTrue(s.autoEqProfileTitle.isNotBlank())
            assertTrue(s.autoEqProfileDesc.isNotBlank())
            assertTrue(s.shareSongCard.isNotBlank())
            assertTrue(s.shareModeSongCard.isNotBlank())
            assertTrue(s.shareModeLyricCard.isNotBlank())
            assertTrue(s.sharePhoneV1.isNotBlank())
            assertTrue(s.sharePhoneV2.isNotBlank())
            assertTrue(s.shareBgSolid.isNotBlank())
            assertTrue(s.shareBgBlurCover.isNotBlank())
            assertTrue(s.shareSolidColorLabel.isNotBlank())
            assertTrue(s.ambientMixerTitle.isNotBlank())
            assertTrue(s.ambientRain.isNotBlank())
            assertTrue(s.ambientOcean.isNotBlank())
            assertTrue(s.ambientVinyl.isNotBlank())
            assertTrue(s.ambientCafe.isNotBlank())
            assertTrue(s.editTrackInfoTitle.isNotBlank())
            assertTrue(s.editTrackSavedToast.isNotBlank())
            assertTrue(s.songRadioAction.isNotBlank())
            assertTrue(s.songRadioStartedToast.isNotBlank())
            assertTrue(s.voiceSearchCd.isNotBlank())
            assertTrue(s.copyLyricsAction.isNotBlank())
            assertTrue(s.lyricsCopiedToast.isNotBlank())
            assertTrue(s.exportLrcAction.isNotBlank())
            assertTrue(s.lrcExportedToast.isNotBlank())
            assertTrue(s.cleanDuplicatesAction.isNotBlank())
            assertTrue(s.noDuplicatesFoundToast.isNotBlank())
            assertTrue(s.longPressPlaylistsTitle.isNotBlank())
            assertTrue(s.quickNewPlaylistHint.isNotBlank())
            assertTrue(s.greetingMorning.isNotBlank())
            assertTrue(s.greetingAfternoon.isNotBlank())
            assertTrue(s.greetingEvening.isNotBlank())
            assertTrue(s.greetingNight.isNotBlank())
            assertTrue(s.continueListeningTitle.isNotBlank())
            assertTrue(s.visualSyncTitle.isNotBlank())
            assertTrue(s.visualSyncHere.isNotBlank())
            assertTrue(s.queueVibeMatch.isNotBlank())
            assertTrue(s.queueClearPlayed.isNotBlank())
            assertTrue(s.skipSilenceTitle.isNotBlank())
            assertTrue(s.loudnessLimiterTitle.isNotBlank())
            assertTrue(s.bpmMetronomeTitle.isNotBlank())
            assertTrue(s.wakeAlarmTitle.isNotBlank())
            assertTrue(s.musicQuizTitle.isNotBlank())
            assertTrue(s.recapPassportAction.isNotBlank())
            assertTrue(s.cacheCleanerTitle.isNotBlank())
            assertTrue(s.customWallpaperTitle.isNotBlank())
            assertTrue(s.hapticBassPulseTitle.isNotBlank())
            assertTrue(s.chordModeTitle.isNotBlank())
            assertTrue(s.copyActionShort.isNotBlank())
            assertTrue(formatLocalized(s.chordTransposeFmt, 2).contains("+2"))
            assertTrue(formatLocalized(s.multiSelectLyricsCountFmt, 3).contains("3"))
            assertTrue(formatLocalized(s.upNextPillFmt, "Blue").contains("Blue"))
            assertTrue(formatLocalized(s.duplicatesCleanedFmt, 3).contains("3"))
            assertTrue(formatLocalized(s.quickPlaylistCreatedFmt, "Mix").contains("Mix"))
            assertTrue(formatLocalized(s.wakeAlarmScheduledToastFmt, "07:00").contains("07:00"))
            assertTrue(formatLocalized(s.musicQuizScoreFmt, 30).contains("30"))
            assertTrue(formatLocalized(s.cacheCleanerSizeFmt, "12 MB").contains("12 MB"))
            ThemeAccentMode.entries.forEach { assertTrue(s.themeAccentLabel(it).isNotBlank()) }
            PlaybackEffectPreset.entries.forEach { assertTrue(s.effectPresetLabel(it).isNotBlank()) }
            LyricsRenderEngine.entries.forEach { assertTrue(s.lyricsRenderEngineLabel(it).isNotBlank()) }
            SeekBarStyle.entries.forEach { assertTrue(s.seekBarStyleLabel(it).isNotBlank()) }
            PlayerFontPreset.entries.forEach { assertTrue(s.fontPresetLabel(it).isNotBlank()) }
            LandscapeLyricsSide.entries.forEach { assertTrue(s.landscapeSideLabel(it).isNotBlank()) }
            assertTrue(s.appIconSectionTitle.isNotBlank())
            assertTrue(s.appIconSectionSubtitle.isNotBlank())
            assertTrue(formatLocalized(s.appIconUpdatedToastFmt, "Cobalt").contains("Cobalt"))
            AppIconVariant.entries.forEach { variant ->
                assertTrue(s.appIconLabel(variant).isNotBlank())
                assertTrue(s.appIconDescription(variant).isNotBlank())
            }
            assertTrue(formatLocalized(s.librarySummaryFmt, 3, 2, 1).contains("3"))
            assertTrue(formatLocalized(s.backupExportedFmt, 5).contains("5"))
            assertTrue(formatLocalized(s.diScaleFmt, 110).contains("110"))
            assertTrue(formatLocalized(s.savedToNamedPlaylistToastFmt, "Mix").contains("Mix"))
            assertTrue(formatLocalized(s.fontUsingFileFmt, "Custom.ttf").contains("Custom.ttf"))
            assertTrue(formatLocalized(s.fontFallbackNoticeFmt, "roman_serif").contains("roman_serif"))
            assertTrue(formatLocalized(s.textSizeFmt, 110).contains("110"))
            assertTrue(formatLocalized(s.syncOffsetFmt, "+0.5").isNotBlank())
            assertTrue(formatLocalized(s.recapStreakDaysFmt, 3).contains("3"))
            assertTrue(formatLocalized(s.hoursMinutesFmt, 2, 15).contains("2"))
        }
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.fromCode("unknown-xx"))
    }

    @Test
    fun auvalysIslandConfig_serializationPresetsAndGeometry_areValid() {
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val base = IslandConfig(
            enabled = true,
            style = IslandStyle.LIQUID,
            pillWidth = 210f,
            pillHeight = 40f,
            landX = Float.NaN,
            landDistance = Float.NaN,
        )
        val encoded = json.encodeToString(base.sanitizeForJson())
        val decoded = json.decodeFromString<IslandConfig>(encoded).restoreNaNs()
        assertEquals(base.style, decoded.style)
        assertTrue(decoded.landX.isNaN())
        assertTrue(decoded.landDistance.isNaN())

        val liquidPreset = IslandPreset.LIQUID.applyTo(IslandConfig())
        assertEquals(IslandStyle.LIQUID, liquidPreset.style)
        val neonPreset = IslandPreset.NEON.applyTo(IslandConfig())
        assertEquals(IslandStyle.CUSTOM, neonPreset.style)

        val spring = Spring.morph()
        spring.snap(0f, now = 100L)
        spring.animateTo(1f, now = 100L)
        assertTrue(spring.value(now = 250L) > 0f)
        assertTrue(spring.value(now = 2500L) > 0.99f)
    }

    @Test
    fun gaplessRepeatRule_matchesSingleQueueAndRepeatOneExceptSleepFinishCurrentSong() {
        val trackA = Track(id = "a", title = "A", artist = "Artist")
        val trackB = Track(id = "b", title = "B", artist = "Artist")

        assertFalse(
            PlaybackManager.shouldUseNativeRepeatOne(
                PlayerUiState(queue = listOf(trackA), repeatMode = RepeatMode.OFF),
                SleepTimerState(),
            ),
        )
        assertTrue(
            PlaybackManager.shouldUseNativeRepeatOne(
                PlayerUiState(queue = listOf(trackA, trackB), repeatMode = RepeatMode.ONE),
                SleepTimerState(),
            ),
        )
        assertTrue(
            PlaybackManager.shouldUseNativeRepeatOne(
                PlayerUiState(queue = listOf(trackA), repeatMode = RepeatMode.ALL),
                SleepTimerState(),
            ),
        )
        assertFalse(
            PlaybackManager.shouldUseNativeRepeatOne(
                PlayerUiState(queue = listOf(trackA, trackB), repeatMode = RepeatMode.ALL),
                SleepTimerState(),
            ),
        )
        assertFalse(
            PlaybackManager.shouldUseNativeRepeatOne(
                PlayerUiState(queue = listOf(trackA), repeatMode = RepeatMode.ONE),
                SleepTimerState(isActive = true, finishCurrentSong = true),
            ),
        )
    }

    @Test
    fun orbiTuneLyricsParser_insertsInstrumentalBreaksAndComputesWordProgress() {
        val raw = """
            [00:08.00]<00:08.00>v1: Hello <00:09.00>world
            [00:22.00]<00:22.00>v2: Answer <00:23.00>back
        """.trimIndent()

        val bundle = OrbiTuneLyricsParser.parseToOrbiTuneLines(
            rawContent = raw,
            songDurationMs = 36_000L,
        )

        // Intro (0..8s), vocal 1 (8..), mid-break (>6.5s), vocal 2 (22..), outro (>=5s)
        assertTrue(bundle.hasWordTimings)
        assertTrue(bundle.showsDuetAlignment)
        assertEquals(5, bundle.lines.size)
        assertTrue(bundle.lines[0].isInstrumental)
        assertEquals(0L, bundle.lines[0].startMs)
        assertFalse(bundle.lines[1].isInstrumental)
        assertEquals("Hello world", bundle.lines[1].text)
        assertEquals(0, bundle.lines[1].alignment)
        assertTrue(bundle.lines[2].isInstrumental)
        assertFalse(bundle.lines[3].isInstrumental)
        assertEquals(1, bundle.lines[3].alignment)
        assertTrue(bundle.lines[4].isInstrumental)

        // Active line transitions cleanly out of instrumental break when vocals start
        assertEquals(0, OrbiTuneLyricsParser.findActiveLineIndex(bundle.lines, 2_500L))
        assertEquals(1, OrbiTuneLyricsParser.findActiveLineIndex(bundle.lines, 8_200L))
        assertEquals(2, OrbiTuneLyricsParser.findActiveLineIndex(bundle.lines, 16_000L))
        assertEquals(3, OrbiTuneLyricsParser.findActiveLineIndex(bundle.lines, 22_500L))

        // Word sweep progress interpolation
        val sampleWord = LyricsFormat.WordTiming(startMs = 8_000L, text = "Hello ")
        assertEquals(0f, OrbiTuneLyricsParser.computeWordProgress(sampleWord, 9_000L, 8_000L), 0.001f)
        assertEquals(0.5f, OrbiTuneLyricsParser.computeWordProgress(sampleWord, 9_000L, 8_500L), 0.001f)
        assertEquals(1f, OrbiTuneLyricsParser.computeWordProgress(sampleWord, 9_000L, 9_200L), 0.001f)
    }

    @Test
    fun orbiTuneLyricsParser_parsesQrcLinesAndTimings() {
        val qrc = """[LyricContent="[1000,2000]Orbit(1000,800)Tune(1800,1200)"]"""
        val bundle = OrbiTuneLyricsParser.parseToOrbiTuneLines(qrc, songDurationMs = 10_000L)
        assertTrue(bundle.hasWordTimings)
        assertEquals("OrbitTune", bundle.lines.first { !it.isInstrumental }.text)
        assertEquals(2, bundle.lines.first { !it.isInstrumental }.words.size)
    }

    @Test
    fun abLoopTransition_followsMarkAConfirmBAndClearRule() {
        val markA = PlaybackManager.computeNextAbLoop(startMs = null, endMs = null, posMs = 12_000L)
        assertEquals(12_000L to null, markA)

        val invalidTooClose = PlaybackManager.computeNextAbLoop(startMs = 12_000L, endMs = null, posMs = 12_150L)
        assertEquals(null to null, invalidTooClose)

        val markB = PlaybackManager.computeNextAbLoop(startMs = 12_000L, endMs = null, posMs = 24_500L)
        assertEquals(12_000L to 24_500L, markB)

        val cleared = PlaybackManager.computeNextAbLoop(startMs = 12_000L, endMs = 24_500L, posMs = 18_000L)
        assertEquals(null to null, cleared)
    }

    @Test
    fun preReleaseModels_andSweptLyricComputation_workAsExpected() {
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

        val eqProfile = DeviceEqProfile(
            route = AudioRouteType.BLUETOOTH,
            enabled = true,
            bassStrength = 650,
            bandLevels = listOf(120, 60, 0, -40, 200),
        )
        assertEquals(eqProfile, json.decodeFromString<DeviceEqProfile>(json.encodeToString(eqProfile)))

        val tagOverride = TrackTagOverride(
            trackId = "vid_123",
            customTitle = "Midnight Silver",
            customArtist = "OrbiTune",
            customAlbum = "Obsidian",
            customArtworkUri = "file:///cover.jpg",
        )
        assertEquals(tagOverride, json.decodeFromString<TrackTagOverride>(json.encodeToString(tagOverride)))

        val snapshot = PlaybackSessionSnapshot(
            queue = listOf(Track(id = "vid_123", title = "Song", artist = "Artist", durationSec = 200)),
            currentIndex = 0,
            positionMs = 45_000L,
            shuffleEnabled = true,
            repeatMode = RepeatMode.ALL,
            savedAtMs = 1_700_000_123L,
        )
        assertEquals(snapshot, json.decodeFromString<PlaybackSessionSnapshot>(json.encodeToString(snapshot)))

        val ambient = AmbientSoundscapeState(
            enabled = true,
            rainLevel = 0.6f,
            wavesLevel = 0.25f,
            vinylLevel = 0.4f,
            cafeLevel = 0.1f,
            masterVolume = 0.7f,
        )
        assertEquals(ambient, json.decodeFromString<AmbientSoundscapeState>(json.encodeToString(ambient)))
        assertTrue(NowPlayingCoverStyle.VINYL_DISC in NowPlayingCoverStyle.entries)

        val lineTimed = LyricLineUi(startMs = 1_000L, endMs = 3_000L, text = "Silver glow", words = emptyList())
        assertEquals(0f, computeLineFilledChars(lineTimed, 500L), 0.01f)
        assertEquals(5.5f, computeLineFilledChars(lineTimed, 2_000L), 0.1f)
        assertEquals(11f, computeLineFilledChars(lineTimed, 4_000L), 0.01f)
    }

    @Test
    fun lyricsMotionClockGlideAndLetterPlan_workAsExpected() {
        val clock = OrbiTuneLyricsClock()
        assertEquals(1_000L, clock.update(10_000_000L, 1_000L, playing = true, speed = 1f))
        assertFalse(clock.jumped)

        val stepped = clock.update(26_666_667L, 1_017L, playing = true, speed = 1f)
        assertTrue(stepped in 1_005L..1_030L)
        assertFalse(clock.jumped)

        // Seeking forward triggers instant jump
        val seeked = clock.update(43_333_334L, 15_000L, playing = true, speed = 1f)
        assertEquals(15_000L, seeked)
        assertTrue(clock.jumped)

        val glide = OrbiTuneScrollGlide()
        glide.snapTo(0f, 0L)
        glide.glideTo(400f, 1_000_000L)
        assertTrue(glide.valueAt(200_000_000L) > 150f)
        assertTrue(glide.valueAt(900_000_000L) > 395f)

        val heldLine = LyricLineUi(startMs = 1_000L, endMs = 4_000L, text = "Oh-oh-oh tonight")
        val letterPlan = buildOrbiTuneLetterPlan(heldLine, 4_000L)
        assertEquals(OrbiTuneLetterKind.LETTERS, letterPlan?.kind)
        assertTrue(letterPlan!!.words.first().held)

        val rtlLine = LyricLineUi(startMs = 1_000L, endMs = 4_000L, text = "مرحبا بكم")
        val wordPlan = buildOrbiTuneLetterPlan(rtlLine, 4_000L)
        assertEquals(OrbiTuneLetterKind.WORDS, wordPlan?.kind)

        val plainLine = LyricLineUi(startMs = 1_000L, endMs = 4_000L, text = "Plain smooth line")
        assertNull(buildOrbiTuneLetterPlan(plainLine, 4_000L))
    }

    @Test
    fun releaseReadinessFeatures_artworkChordsVibeMatchBpmAlarmAndParticles_workAsExpected() {
        assertEquals(
            "https://lh3.googleusercontent.com/abc=w1080-h1080-l90-rj",
            highResArtworkUrl("https://lh3.googleusercontent.com/abc=w120-h120-l90-rj", 1080),
        )
        assertEquals(
            "https://yt3.ggpht.com/xyz=w1080-h1080-l90-rj",
            highResArtworkUrl("https://yt3.ggpht.com/xyz=s120-c-k-c0x00ffffff-no-rj", 1080),
        )
        assertEquals(
            "https://i.ytimg.com/vi/abc123/sddefault.jpg",
            highResArtworkUrl("https://i.ytimg.com/vi/abc123/hqdefault.jpg"),
        )

        assertEquals("Bm", OrbiTuneChords.transposeChord("Am", 2))
        assertEquals("F/C", OrbiTuneChords.transposeChord("C/G", 5))
        val inlineChords = OrbiTuneChords.lineChordsFor(
            lineText = "[Dm7]Waiting for [G7]sunrise",
            lineIndex = 0,
            songSeed = "seed1",
            transposeSemitones = 2,
        )
        assertEquals(listOf("Em7", "A7"), inlineChords)

        val seed = Track(id = "s", title = "Seed", artist = "Artist A", durationSec = 200)
        val u1 = Track(id = "u1", title = "U1", artist = "Artist A", durationSec = 202)
        val u2 = Track(id = "u2", title = "U2", artist = "Artist B", durationSec = 205)
        val matched = PlaybackManager.computeVibeMatchedUpcoming(seed, listOf(u1, u2, u1))
        assertEquals(2, matched.size)
        assertEquals("u2", matched.first().id)

        assertEquals(120, BpmMetronomeHelper.computeTapBpm(listOf(1000L, 1500L, 2000L, 2500L)))
        assertNull(BpmMetronomeHelper.computeTapBpm(listOf(1000L)))

        val now = 1_700_000_000_000L
        val nextAlarm = WakeAlarmReceiver.computeNextAlarmTriggerMillis(7, 30, nowMillis = now)
        assertTrue(nextAlarm > now)
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val wakeCfg = WakeAlarmConfig(enabled = true, hour = 6, minute = 45, fadeInSec = 30)
        assertEquals(wakeCfg, json.decodeFromString<WakeAlarmConfig>(json.encodeToString(wakeCfg)))
    }

    @Test
    fun appIconVariants_all12HaveUniqueIdsAliasesAndResolveSafely() {
        assertEquals(12, AppIconVariant.entries.size)
        assertEquals(12, AppIconVariant.entries.map { it.id }.distinct().size)
        assertEquals(12, AppIconVariant.entries.map { it.aliasClassName }.distinct().size)
        AppIconVariant.entries.forEach { variant ->
            assertEquals(variant, AppIconVariant.fromId(variant.id))
            assertEquals(variant, AppIconVariant.fromId(variant.name))
            assertTrue(variant.aliasClassName.startsWith("app.orbitune.MainActivity"))
        }
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromId(null))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromId("unknown_icon"))
    }

    @Test
    fun floatingLyricsConfigAndBluetoothAutoPlay_serializeAndDefaultProperly() {
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

        val defaultFloating = FloatingLyricsConfig()
        assertFalse(defaultFloating.enabled)
        assertFalse(defaultFloating.locked)
        assertEquals(FloatingLyricsBgStyle.DARK_GLASS, defaultFloating.bgStyle)
        assertEquals(FloatingLyricsAlign.CENTER, defaultFloating.align)

        val customFloating = FloatingLyricsConfig(
            enabled = true,
            locked = true,
            showInsideApp = true,
            fontScale = 1.25f,
            bgStyle = FloatingLyricsBgStyle.LIGHT_GLASS,
            opacity = 92,
            textColorArgb = 0xFF101216L,
            accentColorArgb = 0xFF34C759L,
            maxWidthDp = 320,
            align = FloatingLyricsAlign.LEFT,
            showNextLine = false,
            showTranslation = true,
            showRomanization = false,
            posXFraction = 0.25f,
            posYFraction = 0.65f,
        )
        assertEquals(customFloating, json.decodeFromString<FloatingLyricsConfig>(json.encodeToString(customFloating)))

        val defaultPlayback = AudioPlaybackConfig()
        assertFalse(defaultPlayback.autoPlayOnBluetoothConnect)
        val btPlayback = defaultPlayback.copy(autoPlayOnBluetoothConnect = true)
        assertEquals(btPlayback, json.decodeFromString<AudioPlaybackConfig>(json.encodeToString(btPlayback)))
    }

    @Test
    fun playlistFallbackParser_parsesTwoColumnBrowseAndContinuationSafely() {
        val browseJson = """
        {
          "contents": {
            "twoColumnBrowseResultsRenderer": {
              "tabs": [{
                "tabRenderer": {
                  "content": {
                    "sectionListRenderer": {
                      "contents": [{
                        "musicResponsiveHeaderRenderer": {
                          "title": { "runs": [{ "text": "Midnight Vibes" }] },
                          "subtitle": { "runs": [{ "text": "Playlist" }, { "text": " • " }, { "text": "2026" }] },
                          "secondSubtitle": { "runs": [{ "text": "2 songs" }] },
                          "straplineTextOne": {
                            "runs": [{
                              "text": "OrbiTune Curator",
                              "navigationEndpoint": { "browseEndpoint": { "browseId": "UCcurator1" } }
                            }]
                          },
                          "thumbnail": {
                            "musicThumbnailRenderer": {
                              "thumbnail": {
                                "thumbnails": [{ "url": "https://example.com/pl_cover.jpg", "width": 544, "height": 544 }]
                              }
                            }
                          }
                        }
                      }]
                    }
                  }
                }
              }],
              "secondaryContents": {
                "sectionListRenderer": {
                  "contents": [{
                    "musicPlaylistShelfRenderer": {
                      "contents": [{
                        "musicResponsiveListItemRenderer": {
                          "overlay": {
                            "musicItemThumbnailOverlayRenderer": {
                              "content": {
                                "musicPlayButtonRenderer": {
                                  "playNavigationEndpoint": {
                                    "watchEndpoint": { "videoId": "vid001" }
                                  }
                                }
                              }
                            }
                          },
                          "thumbnail": {
                            "musicThumbnailRenderer": {
                              "thumbnail": {
                                "thumbnails": [{ "url": "https://example.com/s1.jpg", "width": 226, "height": 226 }]
                              }
                            }
                          },
                          "flexColumns": [
                            {
                              "musicResponsiveListItemFlexColumnRenderer": {
                                "text": {
                                  "runs": [{
                                    "text": "Silver Horizon",
                                    "navigationEndpoint": { "watchEndpoint": { "videoId": "vid001" } }
                                  }]
                                }
                              }
                            },
                            {
                              "musicResponsiveListItemFlexColumnRenderer": {
                                "text": {
                                  "runs": [{
                                    "text": "Luna Nova",
                                    "navigationEndpoint": { "browseEndpoint": { "browseId": "UCartist1" } }
                                  }]
                                }
                              }
                            }
                          ],
                          "fixedColumns": [
                            {
                              "musicResponsiveListItemFixedColumnRenderer": {
                                "text": { "runs": [{ "text": "3:45" }] }
                              }
                            }
                          ]
                        }
                      }],
                      "continuations": [{
                        "nextContinuationData": { "continuation": "CONT_TOKEN_123" }
                      }]
                    }
                  }]
                }
              }
            }
          }
        }
        """.trimIndent()

        val parsed = YouTubeClientManager.parsePlaylistBrowseJson("VLPLtest123", browseJson)
        assertNotNull(parsed)
        assertEquals("PLtest123", parsed!!.playlist.id)
        assertEquals("Midnight Vibes", parsed.playlist.title)
        assertEquals("OrbiTune Curator", parsed.playlist.author?.name)
        assertEquals(1, parsed.songs.size)
        assertEquals("vid001", parsed.songs.first().id)
        assertEquals("Silver Horizon", parsed.songs.first().title)
        assertEquals(225, parsed.songs.first().duration)
        assertEquals("CONT_TOKEN_123", parsed.songsContinuation)

        val contJson = """
        {
          "continuationContents": {
            "musicPlaylistShelfContinuation": {
              "contents": [{
                "musicResponsiveListItemRenderer": {
                  "flexColumns": [
                    {
                      "musicResponsiveListItemFlexColumnRenderer": {
                        "text": {
                          "runs": [{
                            "text": "Echoes in Glass",
                            "navigationEndpoint": { "watchEndpoint": { "videoId": "vid002" } }
                          }]
                        }
                      }
                    },
                    {
                      "musicResponsiveListItemFlexColumnRenderer": {
                        "text": { "runs": [{ "text": "Astra" }] }
                      }
                    }
                  ],
                  "fixedColumns": [
                    {
                      "musicResponsiveListItemFixedColumnRenderer": {
                        "text": { "runs": [{ "text": "4:05" }] }
                      }
                    }
                  ]
                }
              }]
            }
          }
        }
        """.trimIndent()

        val contParsed = YouTubeClientManager.parsePlaylistContinuationJson(contJson)
        assertNotNull(contParsed)
        assertEquals(1, contParsed!!.songs.size)
        assertEquals("vid002", contParsed.songs.first().id)
        assertEquals("Echoes in Glass", contParsed.songs.first().title)
        assertEquals(245, contParsed.songs.first().duration)
        assertNull(contParsed.continuation)
    }
}


