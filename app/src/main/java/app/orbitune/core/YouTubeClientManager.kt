package app.orbitune.core

import com.lehzz.lyrics.LyricsEngine
import com.lehzz.unduh.StreamSource
import com.maxrave.common.ITAG
import com.maxrave.domain.data.model.radiobuilder.RadioBuilder
import com.maxrave.domain.data.model.radiobuilder.RadioSeed
import com.maxrave.kotlinytmusicscraper.YouTube
import com.maxrave.kotlinytmusicscraper.models.AccountInfo
import com.maxrave.kotlinytmusicscraper.models.BrowseEndpoint
import com.maxrave.kotlinytmusicscraper.models.GridRenderer
import com.maxrave.kotlinytmusicscraper.models.MusicCarouselShelfRenderer
import com.maxrave.kotlinytmusicscraper.models.PlaylistItem
import com.maxrave.kotlinytmusicscraper.models.SectionListRenderer
import com.maxrave.kotlinytmusicscraper.models.SongItem
import com.maxrave.kotlinytmusicscraper.models.WatchEndpoint
import com.maxrave.kotlinytmusicscraper.models.YTItem
import com.maxrave.kotlinytmusicscraper.models.YouTubeLocale
import com.maxrave.kotlinytmusicscraper.models.response.BrowseResponse
import com.maxrave.kotlinytmusicscraper.models.response.PlayerResponse
import com.maxrave.kotlinytmusicscraper.models.youtube.Transcript
import com.maxrave.kotlinytmusicscraper.pages.AlbumPage
import com.maxrave.kotlinytmusicscraper.pages.ArtistPage
import com.maxrave.kotlinytmusicscraper.pages.BrowseResult
import com.maxrave.kotlinytmusicscraper.pages.ExplorePage
import com.maxrave.kotlinytmusicscraper.pages.MoodAndGenres
import com.maxrave.kotlinytmusicscraper.pages.NextResult
import com.maxrave.kotlinytmusicscraper.pages.PlaylistPage
import com.maxrave.kotlinytmusicscraper.pages.RadioBuilderParser
import com.maxrave.kotlinytmusicscraper.pages.RelatedPage
import com.maxrave.kotlinytmusicscraper.pages.SearchPage
import com.maxrave.kotlinytmusicscraper.pages.SearchResult
import app.orbitune.data.model.AudioQuality
import app.orbitune.data.model.ChartSummary
import app.orbitune.data.model.HomeFeed
import app.orbitune.data.model.HomeShelf
import app.orbitune.i18n.AppLanguage
import app.orbitune.i18n.AppStrings
import app.orbitune.i18n.IndonesianStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

class YouTubeClientManager {
    // ONE singleton instance reused everywhere as required.
    val youtube: YouTube = YouTube().apply {
        locale = YouTubeLocale(gl = "ID", hl = "id")
    }

    @Volatile
    var currentStrings: AppStrings = IndonesianStrings

    fun updateLanguage(language: AppLanguage, strings: AppStrings) {
        currentStrings = strings
        youtube.locale = YouTubeLocale(gl = youtube.locale.gl, hl = language.ytHl)
    }

    fun updateCookie(cookie: String?) {
        youtube.cookie = cookie?.takeIf { it.isNotBlank() }
    }

    fun wireLyricsEngine() {
        LyricsEngine.captionFetcher = { videoId, preferLang ->
            withContext(Dispatchers.IO) {
                youtube.getYouTubeCaption(videoId, preferLang)
                    .getOrNull()
                    ?.let { (base, translated) ->
                        base.toLrcString() ?: translated?.toLrcString()
                    }
            }
        }
        LyricsEngine.youTubeLyricsFetcher = { videoId ->
            withContext(Dispatchers.IO) {
                val next = youtube.next(WatchEndpoint(videoId = videoId)).getOrNull()
                val endpoint = next?.lyricsEndpoint ?: return@withContext null
                youtube.lyrics(endpoint).getOrNull()
            }
        }
    }

    suspend fun resolveStreamUrl(videoId: String, quality: AudioQuality): Result<StreamSource> =
        withContext(Dispatchers.IO) {
            runCatching {
                val s = currentStrings
                val (_, playerResponse, _) = youtube.player(videoId).getOrThrow()
                if (playerResponse.playabilityStatus.status != "OK" &&
                    playerResponse.streamingData == null
                ) {
                    error(playerResponse.playabilityStatus.reason ?: s.errorSongUnplayable)
                }
                val streamingData = playerResponse.streamingData
                    ?: error(s.errorStreamDataEmpty)

                val audioFormats = streamingData.adaptiveFormats.filter {
                    it.mimeType.startsWith("audio", ignoreCase = true) && !it.url.isNullOrBlank()
                }
                val chosen = pickAudioFormat(audioFormats, quality)
                    ?: streamingData.formats?.firstOrNull { !it.url.isNullOrBlank() }

                val finalUrl = chosen?.url ?: streamingData.hlsManifestUrl
                    ?: error(s.errorStreamUrlMissing)

                val ext = when {
                    chosen?.mimeType?.contains("webm", ignoreCase = true) == true -> "webm"
                    chosen?.mimeType?.contains("mp4", ignoreCase = true) == true -> "m4a"
                    chosen?.mimeType?.contains("mpeg", ignoreCase = true) == true -> "mp3"
                    else -> "m4a"
                }
                StreamSource(url = finalUrl, extension = ext)
            }
        }

    private fun pickAudioFormat(
        formats: List<PlayerResponse.StreamingData.Format>,
        quality: AudioQuality,
    ): PlayerResponse.StreamingData.Format? {
        if (formats.isEmpty()) return null
        return when (quality) {
            AudioQuality.LOW ->
                formats.firstOrNull { it.itag == ITAG.AUDIO_OPUS_LOW }
                    ?: formats.minByOrNull { it.bitrate }
            AudioQuality.MEDIUM ->
                formats.firstOrNull { it.itag == ITAG.AUDIO_OPUS_MEDIUM }
                    ?: formats.minByOrNull { abs(it.bitrate - 128_000) }
            AudioQuality.HIGH ->
                formats.firstOrNull { it.itag == ITAG.AUDIO_OPUS_HIGH }
                    ?: formats.firstOrNull { it.itag == ITAG.AUDIO_AAC_HIGH }
                    ?: formats.maxByOrNull { it.bitrate }
        }
    }

    suspend fun loadHomeFeed(): HomeFeed = withContext(Dispatchers.IO) {
        coroutineScope {
            val mixedDeferred = async {
                youtube.getMixedForYou().map { parseBrowseShelves(it) }
            }
            val newReleaseDeferred = async { youtube.newRelease() }
            val chartDeferred = async { youtube.getSimpMusicChart() }
            val moodDeferred = async { youtube.moodAndGenres() }

            val mixedRes = mixedDeferred.await()
            val newRes = newReleaseDeferred.await().getOrNull()
            val chartRes = chartDeferred.await().getOrNull()
            val moodRes = moodDeferred.await().getOrDefault(emptyList())

            val fallbackHome = if (mixedRes.getOrNull().isNullOrEmpty()) {
                youtube.customQuery(browseId = "FEmusic_home", setLogin = !youtube.cookie.isNullOrBlank())
                    .map { parseBrowseShelves(it) }
                    .getOrDefault(emptyList())
            } else {
                mixedRes.getOrDefault(emptyList())
            }

            val charts = chartRes?.data?.mapNotNull { item ->
                val plId = item?.youtubePlaylistId?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                ChartSummary(
                    id = item.id ?: plId,
                    name = item.name ?: "Top Chart",
                    country = item.country ?: "Global",
                    description = item.description ?: "",
                    playlistId = plId,
                )
            }.orEmpty()

            HomeFeed(
                mixedForYou = fallbackHome,
                newReleases = newRes?.released.orEmpty(),
                newMusicVideos = newRes?.musicVideo.orEmpty(),
                charts = charts,
                moodCategories = moodRes,
                error = if (fallbackHome.isEmpty() && newRes == null && charts.isEmpty()) {
                    mixedRes.exceptionOrNull()?.message ?: currentStrings.failedToLoadHome
                } else null,
            )
        }
    }

    suspend fun loadRadioBuilder(): Result<RadioBuilder> = withContext(Dispatchers.IO) {
        youtube.radioBuilder()
    }

    suspend fun loadRadioGenres(videoIds: List<String>): List<RadioSeed> =
        withContext(Dispatchers.IO) {
            if (videoIds.isEmpty()) emptyList() else youtube.radioGenres(videoIds)
        }

    suspend fun startBuiltRadio(seedTokens: List<String>, chipIds: List<String>): Result<NextResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val radioId = RadioBuilderParser.radioId(seedTokens, chipIds)
                    ?: error(currentStrings.radioPickAtLeastOneError)
                youtube.next(WatchEndpoint(playlistId = radioId)).getOrThrow()
            }
        }

    suspend fun loadUpNext(videoId: String): Result<NextResult> = withContext(Dispatchers.IO) {
        youtube.next(WatchEndpoint(videoId = videoId, playlistId = "RDAMVM$videoId"))
    }

    suspend fun search(query: String, filter: YouTube.SearchFilter): Result<SearchResult> =
        withContext(Dispatchers.IO) {
            youtube.search(query, filter)
        }

    suspend fun searchContinuation(token: String): Result<SearchResult> =
        withContext(Dispatchers.IO) {
            youtube.searchContinuation(token)
        }

    suspend fun getSearchSuggestions(query: String) =
        withContext(Dispatchers.IO) {
            youtube.getYTMusicSearchSuggestions(query)
        }

    suspend fun getAlbum(browseId: String): Result<AlbumPage> =
        withContext(Dispatchers.IO) {
            youtube.album(browseId)
        }

    suspend fun getArtist(browseId: String): Result<ArtistPage> =
        withContext(Dispatchers.IO) {
            youtube.artist(browseId)
        }

    suspend fun getPlaylist(playlistId: String): Result<PlaylistPage> =
        withContext(Dispatchers.IO) {
            val cleanId = playlistId.removePrefix("VL")
            youtube.playlist(cleanId)
        }

    suspend fun getPlaylistContinuation(token: String) =
        withContext(Dispatchers.IO) {
            youtube.playlistContinuation(token)
        }

    suspend fun getBrowse(endpoint: BrowseEndpoint): Result<BrowseResult> =
        withContext(Dispatchers.IO) {
            youtube.browse(endpoint.browseId, endpoint.params)
        }

    suspend fun getSongInfo(videoId: String) =
        withContext(Dispatchers.IO) {
            youtube.getSongInfo(videoId)
        }

    suspend fun getComments(videoId: String) =
        withContext(Dispatchers.IO) {
            youtube.comments(videoId)
        }

    suspend fun getSkipSegments(videoId: String) =
        withContext(Dispatchers.IO) {
            youtube.getSkipSegments(videoId)
        }

    suspend fun fetchAccountInfo(cookie: String): Result<AccountInfo?> =
        withContext(Dispatchers.IO) {
            youtube.cookie = cookie
            youtube.accountInfo(cookie)
        }

    suspend fun getLibraryPlaylists(): Result<List<PlaylistItem>> =
        withContext(Dispatchers.IO) {
            youtube.getLibraryPlaylists().map { response ->
                parseBrowseShelves(response)
                    .flatMap { it.items }
                    .filterIsInstance<PlaylistItem>()
            }
        }

    suspend fun createYouTubePlaylist(title: String, videoIds: List<String>?) =
        withContext(Dispatchers.IO) {
            youtube.createPlaylist(title, videoIds)
        }

    suspend fun addToYouTubePlaylist(playlistId: String, videoId: String) =
        withContext(Dispatchers.IO) {
            youtube.addPlaylistItem(playlistId, videoId)
        }

    suspend fun setLiked(videoId: String, liked: Boolean) =
        withContext(Dispatchers.IO) {
            if (youtube.cookie.isNullOrBlank()) return@withContext Result.success(0)
            if (liked) youtube.addToLiked(videoId) else youtube.removeFromLiked(videoId)
        }

    suspend fun setSubscribed(channelId: String, subscribed: Boolean) =
        withContext(Dispatchers.IO) {
            if (youtube.cookie.isNullOrBlank()) return@withContext Result.success(0)
            if (subscribed) youtube.subscribeChannel(channelId) else youtube.unsubscribeChannel(channelId)
        }

    private fun parseBrowseShelves(response: BrowseResponse): List<HomeShelf> {
        val contents = response.contents
            ?.singleColumnBrowseResultsRenderer
            ?.tabs
            ?.firstOrNull()
            ?.tabRenderer
            ?.content
            ?.sectionListRenderer
            ?.contents
            ?: response.contents?.sectionListRenderer?.contents
            ?: return emptyList()

        return contents.mapNotNull { section -> parseSection(section) }
    }

    private fun parseSection(content: SectionListRenderer.Content): HomeShelf? {
        content.musicCarouselShelfRenderer?.let { carousel ->
            val title = carousel.header
                ?.musicCarouselShelfBasicHeaderRenderer
                ?.title
                ?.runs
                ?.firstOrNull()
                ?.text
                ?: currentStrings.shelfRecommendationsFallback
            val items = carousel.contents.mapNotNull { item ->
                item.musicTwoRowItemRenderer?.let { RelatedPage.fromMusicTwoRowItemRenderer(it) }
                    ?: item.musicResponsiveListItemRenderer?.let {
                        SearchPage.toYTItem(it) ?: RelatedPage.fromMusicResponsiveListItemRenderer(it)
                    }
            }
            if (items.isNotEmpty()) return HomeShelf(title = title, items = items)
        }

        content.gridRenderer?.let { grid ->
            val title = grid.header?.gridHeaderRenderer?.title?.runs?.firstOrNull()?.text
                ?: currentStrings.shelfCollectionFallback
            val items = grid.items.mapNotNull { item ->
                item.musicTwoRowItemRenderer?.let { RelatedPage.fromMusicTwoRowItemRenderer(it) }
            }
            if (items.isNotEmpty()) return HomeShelf(title = title, items = items)
        }

        content.musicShelfRenderer?.let { shelf ->
            val title = shelf.title?.runs?.firstOrNull()?.text ?: currentStrings.shelfTrackListFallback
            val items = shelf.contents.orEmpty().mapNotNull { row ->
                row.musicResponsiveListItemRenderer?.let {
                    SearchPage.toYTItem(it) ?: RelatedPage.fromMusicResponsiveListItemRenderer(it)
                }
            }
            if (items.isNotEmpty()) return HomeShelf(title = title, items = items)
        }

        return null
    }

    private fun Transcript.toLrcString(): String? {
        val lines = text.mapNotNull { entry ->
            val startSec = entry.start.toDoubleOrNull() ?: return@mapNotNull null
            val totalMs = (startSec * 1000.0).toLong().coerceAtLeast(0L)
            val min = totalMs / 60_000L
            val sec = (totalMs / 1_000L) % 60L
            val cs = (totalMs % 1_000L) / 10L
            val cleanText = entry.content.replace("\n", " ").trim()
            if (cleanText.isEmpty()) return@mapNotNull null
            String.format(Locale.US, "[%02d:%02d.%02d]%s", min, sec, cs, cleanText)
        }
        return lines.joinToString("\n").takeIf { it.isNotBlank() }
    }
}
