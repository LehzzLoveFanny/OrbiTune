package app.orbitune.core

import androidx.annotation.VisibleForTesting
import com.lehzz.lyrics.LyricsEngine
import com.lehzz.unduh.StreamSource
import com.maxrave.common.ITAG
import com.maxrave.domain.data.model.radiobuilder.RadioBuilder
import com.maxrave.domain.data.model.radiobuilder.RadioSeed
import com.maxrave.kotlinytmusicscraper.YouTube
import com.maxrave.kotlinytmusicscraper.models.AccountInfo
import com.maxrave.kotlinytmusicscraper.models.Album
import com.maxrave.kotlinytmusicscraper.models.Artist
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
import com.maxrave.kotlinytmusicscraper.pages.PlaylistContinuationPage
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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class YouTubeClientManager {
    // ONE singleton instance reused everywhere as required.
    val youtube: YouTube = YouTube().apply {
        locale = YouTubeLocale(gl = "ID", hl = "id")
    }

    private val fallbackHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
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
            val cleanId = playlistId.trim().removePrefix("VL")
            val primary = youtube.playlist(cleanId)
            val primaryPage = primary.getOrNull()
            if (primaryPage != null && primaryPage.songs.isNotEmpty()) {
                return@withContext primary
            }
            val fallback = fetchPlaylistViaBrowse(cleanId)
            if (fallback.isSuccess) {
                fallback
            } else {
                primary
            }
        }

    suspend fun getPlaylistContinuation(token: String): Result<PlaylistContinuationPage> =
        withContext(Dispatchers.IO) {
            val primary = youtube.playlistContinuation(token)
            if (primary.isSuccess && primary.getOrNull()?.songs?.isNotEmpty() == true) {
                return@withContext primary
            }
            val fallback = fetchPlaylistContinuationViaBrowse(token)
            if (fallback.isSuccess) fallback else primary
        }

    private fun fetchPlaylistViaBrowse(cleanId: String): Result<PlaylistPage> = runCatching {
        val browseId = if (cleanId.startsWith("VL")) cleanId else "VL$cleanId"
        val body = JSONObject().apply {
            put("context", buildWebRemixContext())
            put("browseId", browseId)
        }
        val raw = executeBrowsePost(body.toString(), continuationToken = null)
        parsePlaylistBrowseJson(cleanId, raw)
            ?: error(currentStrings.failedLoadPlaylist)
    }

    private fun fetchPlaylistContinuationViaBrowse(token: String): Result<PlaylistContinuationPage> = runCatching {
        val body = JSONObject().apply {
            put("context", buildWebRemixContext())
            put("continuation", token)
        }
        val raw = executeBrowsePost(body.toString(), continuationToken = token)
        parsePlaylistContinuationJson(raw)
            ?: error(currentStrings.failedLoadPlaylist)
    }

    private fun buildWebRemixContext(): JSONObject = JSONObject().apply {
        put(
            "client",
            JSONObject().apply {
                put("clientName", "WEB_REMIX")
                put("clientVersion", "1.20250915.03.00")
                put("hl", youtube.locale.hl)
                put("gl", youtube.locale.gl)
            },
        )
    }

    private fun executeBrowsePost(jsonBody: String, continuationToken: String?): String {
        val url = if (!continuationToken.isNullOrBlank()) {
            "https://music.youtube.com/youtubei/v1/browse?ctoken=${java.net.URLEncoder.encode(continuationToken, "UTF-8")}&continuation=${java.net.URLEncoder.encode(continuationToken, "UTF-8")}&type=next&prettyPrint=false"
        } else {
            "https://music.youtube.com/youtubei/v1/browse?prettyPrint=false"
        }
        val reqBuilder = Request.Builder()
            .url(url)
            .post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
            .header("Origin", "https://music.youtube.com")
            .header("Referer", "https://music.youtube.com/")
            .header("X-YouTube-Client-Name", "67")
            .header("X-YouTube-Client-Version", "1.20250915.03.00")

        val cookie = youtube.cookie?.takeIf { it.isNotBlank() }
        if (cookie != null) {
            reqBuilder.header("Cookie", cookie)
            extractCookieValue(cookie, "SAPISID")?.let { sapisid ->
                reqBuilder.header("Authorization", buildSapisidHash(sapisid, "https://music.youtube.com"))
            }
        }

        fallbackHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful || raw.isBlank()) {
                error("HTTP ${resp.code}")
            }
            return raw
        }
    }

    private fun extractCookieValue(cookieHeader: String, key: String): String? {
        return cookieHeader.split(";")
            .asSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith("$key=") }
            ?.substringAfter('=')
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    private fun buildSapisidHash(sapisid: String, origin: String): String {
        val ts = System.currentTimeMillis() / 1000L
        val digest = MessageDigest.getInstance("SHA-1")
            .digest("$ts $sapisid $origin".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${ts}_$digest"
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

    internal companion object {
        private val fallbackJson = Json { ignoreUnknownKeys = true }

        private fun JsonObject?.obj(key: String): JsonObject? = this?.get(key) as? JsonObject
        private fun JsonObject?.arr(key: String): JsonArray? = this?.get(key) as? JsonArray
        private fun JsonArray?.objAt(index: Int): JsonObject? = this?.getOrNull(index) as? JsonObject
        private fun JsonObject?.str(key: String): String? =
            (this?.get(key) as? JsonPrimitive)?.contentOrNull

        @VisibleForTesting
        internal fun parsePlaylistBrowseJson(playlistId: String, rawJson: String): PlaylistPage? {
            val cleanId = playlistId.trim().removePrefix("VL")
            val root = runCatching { fallbackJson.parseToJsonElement(rawJson).jsonObject }.getOrNull()
                ?: return null
            val contents = root.obj("contents")

            val twoCol = contents.obj("twoColumnBrowseResultsRenderer")
            val singleCol = contents.obj("singleColumnBrowseResultsRenderer")

            val headerObj = resolvePlaylistHeaderObject(root, twoCol, singleCol)
            val title = extractRunsText(headerObj.obj("title"))
                ?.takeIf { it.isNotBlank() }
                ?: "Playlist"
            val thumbnailUrl = extractBestThumbnailUrl(headerObj)
            val songCountText = extractRunsText(headerObj.obj("secondSubtitle"))
                ?: extractRunsText(headerObj.obj("subtitle"))
            val authorName = extractHeaderAuthor(headerObj)

            val shelfList = collectPlaylistShelves(twoCol, singleCol)
            val songs = mutableListOf<SongItem>()
            var songsContinuation: String? = null
            var sectionContinuation: String? = null

            for (shelf in shelfList) {
                val shelfContents = shelf.arr("contents")
                if (shelfContents != null) {
                    for (i in 0 until shelfContents.size) {
                        val entry = shelfContents.objAt(i) ?: continue
                        entry.obj("musicResponsiveListItemRenderer")?.let { row ->
                            parseSongRow(row)?.let { songs.add(it) }
                        }
                        if (songsContinuation == null) {
                            songsContinuation = extractContinuationItemToken(entry)
                        }
                    }
                }
                if (songsContinuation == null) {
                    songsContinuation = extractNextContinuation(shelf)
                }
            }

            if (sectionContinuation == null) {
                val secondarySection = twoCol
                    .obj("secondaryContents")
                    .obj("sectionListRenderer")
                val singleSection = singleCol
                    .arr("tabs")
                    .objAt(0)
                    .obj("tabRenderer")
                    .obj("content")
                    .obj("sectionListRenderer")
                sectionContinuation = extractNextContinuation(secondarySection)
                    ?: extractNextContinuation(singleSection)
            }

            if (songs.isEmpty() && title == "Playlist" && headerObj == null) {
                return null
            }

            val playlistItem = PlaylistItem(
                id = cleanId,
                title = title,
                author = authorName?.let { Artist(name = it, id = null) },
                songCountText = songCountText,
                thumbnail = thumbnailUrl,
                playEndpoint = WatchEndpoint(
                    videoId = songs.firstOrNull()?.id,
                    playlistId = cleanId,
                ),
                shuffleEndpoint = WatchEndpoint(
                    playlistId = cleanId,
                    params = "wAEB",
                ),
                radioEndpoint = WatchEndpoint(
                    playlistId = "RDAMPL$cleanId",
                    params = "wAEB",
                ),
            )

            return PlaylistPage(
                playlist = playlistItem,
                songs = songs,
                songsContinuation = songsContinuation,
                continuation = sectionContinuation,
            )
        }

        @VisibleForTesting
        internal fun parsePlaylistContinuationJson(rawJson: String): PlaylistContinuationPage? {
            val root = runCatching { fallbackJson.parseToJsonElement(rawJson).jsonObject }.getOrNull()
                ?: return null
            val contContents = root.obj("continuationContents")
            val shelfCont = contContents.obj("musicPlaylistShelfContinuation")
                ?: contContents.obj("musicShelfContinuation")

            val songs = mutableListOf<SongItem>()
            var nextToken: String? = extractNextContinuation(shelfCont)

            val contArray = shelfCont.arr("contents")
            if (contArray != null) {
                for (i in 0 until contArray.size) {
                    val entry = contArray.objAt(i) ?: continue
                    entry.obj("musicResponsiveListItemRenderer")?.let { row ->
                        parseSongRow(row)?.let { songs.add(it) }
                    }
                    if (nextToken == null) {
                        nextToken = extractContinuationItemToken(entry)
                    }
                }
            }

            val actions = root.arr("onResponseReceivedActions")
            if (actions != null) {
                for (i in 0 until actions.size) {
                    val action = actions.objAt(i) ?: continue
                    val items = action.obj("appendContinuationItemsAction")
                        .arr("continuationItems")
                        ?: continue
                    for (j in 0 until items.size) {
                        val entry = items.objAt(j) ?: continue
                        entry.obj("musicResponsiveListItemRenderer")?.let { row ->
                            parseSongRow(row)?.let { songs.add(it) }
                        }
                        if (nextToken == null) {
                            nextToken = extractContinuationItemToken(entry)
                        }
                    }
                }
            }

            if (songs.isEmpty() && nextToken == null) return null
            return PlaylistContinuationPage(songs = songs, continuation = nextToken)
        }

        private fun resolvePlaylistHeaderObject(
            root: JsonObject,
            twoCol: JsonObject?,
            singleCol: JsonObject?,
        ): JsonObject? {
            val topHeader = root.obj("header")
            topHeader.obj("musicDetailHeaderRenderer")?.let { return it }
            topHeader.obj("musicResponsiveHeaderRenderer")?.let { return it }
            topHeader.obj("musicEditablePlaylistDetailHeaderRenderer")
                .obj("header")
                .obj("musicResponsiveHeaderRenderer")
                ?.let { return it }

            val primaryContents = (twoCol ?: singleCol)
                .arr("tabs")
                .objAt(0)
                .obj("tabRenderer")
                .obj("content")
                .obj("sectionListRenderer")
                .arr("contents")
                ?: return null

            for (i in 0 until primaryContents.size) {
                val section = primaryContents.objAt(i) ?: continue
                section.obj("musicResponsiveHeaderRenderer")?.let { return it }
                section.obj("musicDetailHeaderRenderer")?.let { return it }
                section.obj("musicEditablePlaylistDetailHeaderRenderer")
                    .obj("header")
                    .obj("musicResponsiveHeaderRenderer")
                    ?.let { return it }
            }
            return null
        }

        private fun collectPlaylistShelves(twoCol: JsonObject?, singleCol: JsonObject?): List<JsonObject> {
            val out = mutableListOf<JsonObject>()
            val secondary = twoCol
                .obj("secondaryContents")
                .obj("sectionListRenderer")
                .arr("contents")
            collectShelvesFromArray(secondary, out)

            if (out.isEmpty()) {
                val primary = (twoCol ?: singleCol)
                    .arr("tabs")
                    .objAt(0)
                    .obj("tabRenderer")
                    .obj("content")
                    .obj("sectionListRenderer")
                    .arr("contents")
                collectShelvesFromArray(primary, out)
            }
            return out
        }

        private fun collectShelvesFromArray(array: JsonArray?, out: MutableList<JsonObject>) {
            if (array == null) return
            for (i in 0 until array.size) {
                val item = array.objAt(i) ?: continue
                item.obj("musicPlaylistShelfRenderer")?.let { out.add(it) }
                item.obj("musicShelfRenderer")?.let { out.add(it) }
            }
        }

        private fun parseSongRow(row: JsonObject): SongItem? {
            val overlayWatch = row.obj("overlay")
                .obj("musicItemThumbnailOverlayRenderer")
                .obj("content")
                .obj("musicPlayButtonRenderer")
                .obj("playNavigationEndpoint")
                .obj("watchEndpoint")

            val flexColumns = row.arr("flexColumns") ?: return null
            val col0Runs = flexColumns.objAt(0)
                .obj("musicResponsiveListItemFlexColumnRenderer")
                .obj("text")
                .arr("runs")

            val title = col0Runs.objAt(0).str("text")?.takeIf { it.isNotBlank() }
                ?: return null
            val col0WatchId = col0Runs.objAt(0)
                .obj("navigationEndpoint")
                .obj("watchEndpoint")
                .str("videoId")
                ?.takeIf { it.isNotBlank() }

            val videoId = row.obj("playlistItemData").str("videoId")?.takeIf { it.isNotBlank() }
                ?: overlayWatch.str("videoId")?.takeIf { it.isNotBlank() }
                ?: col0WatchId
                ?: return null

            val col1Runs = flexColumns.objAt(1)
                .obj("musicResponsiveListItemFlexColumnRenderer")
                .obj("text")
                .arr("runs")
            val parsedArtists = parseArtistsFromRuns(col1Runs)

            val col2Runs = flexColumns.objAt(2)
                .obj("musicResponsiveListItemFlexColumnRenderer")
                .obj("text")
                .arr("runs")
            val album = col2Runs.objAt(0)?.let { run ->
                val name = run.str("text")?.takeIf { it.isNotBlank() } ?: return@let null
                val browseId = run.obj("navigationEndpoint")
                    .obj("browseEndpoint")
                    .str("browseId")
                    ?.takeIf { it.isNotBlank() }
                    ?: return@let null
                Album(name = name, id = browseId)
            }

            val fixed0 = row.arr("fixedColumns").objAt(0)
            val durationText = (fixed0.obj("musicResponsiveListItemFixedColumnRenderer")
                ?: fixed0.obj("musicResponsiveListItemFlexColumnRenderer"))
                .obj("text")
                .arr("runs")
                .objAt(0)
                .str("text")
            val durationSec = parseDurationSeconds(durationText)

            val thumbUrl = extractBestThumbnailUrl(row)
            val badges = row.arr("badges")
            var isExplicit = false
            if (badges != null) {
                for (i in 0 until badges.size) {
                    val iconType = badges.objAt(i)
                        .obj("musicInlineBadgeRenderer")
                        .obj("icon")
                        .str("iconType")
                    if (iconType == "MUSIC_EXPLICIT_BADGE") {
                        isExplicit = true
                        break
                    }
                }
            }

            val playlistId = overlayWatch.str("playlistId")?.takeIf { it.isNotBlank() }
            return SongItem(
                id = videoId,
                title = title,
                artists = parsedArtists,
                album = album,
                duration = durationSec,
                thumbnail = thumbUrl,
                explicit = isExplicit,
                endpoint = WatchEndpoint(videoId = videoId, playlistId = playlistId),
            )
        }

        private fun parseArtistsFromRuns(runs: JsonArray?): List<Artist> {
            if (runs == null || runs.size == 0) {
                return listOf(Artist(name = "YouTube Music", id = null))
            }
            val result = mutableListOf<Artist>()
            for (i in 0 until runs.size) {
                val run = runs.objAt(i) ?: continue
                val text = run.str("text").orEmpty()
                if (text.contains("•")) break
                val trimmed = text.trim()
                if (trimmed.isEmpty() || trimmed == "," || trimmed == "&") continue
                val browseId = run.obj("navigationEndpoint")
                    .obj("browseEndpoint")
                    .str("browseId")
                    ?.takeIf { it.isNotBlank() }
                result.add(Artist(name = trimmed, id = browseId))
            }
            return result.ifEmpty { listOf(Artist(name = "YouTube Music", id = null)) }
        }

        private fun extractHeaderAuthor(headerObj: JsonObject?): String? {
            if (headerObj == null) return null
            val strapline = extractRunsText(headerObj.obj("straplineTextOne"))
            if (!strapline.isNullOrBlank()) return strapline
            val facepile = extractRunsText(
                headerObj.obj("facepile")
                    .obj("avatarStackViewModel")
                    .obj("text"),
            )
            if (!facepile.isNullOrBlank()) return facepile
            val runs = headerObj.obj("subtitle").arr("runs") ?: return null
            val parts = mutableListOf<String>()
            for (i in 0 until runs.size) {
                val text = runs.objAt(i).str("text")?.trim().orEmpty()
                if (text.isNotEmpty() && text != "•") {
                    parts.add(text)
                }
            }
            return parts.firstOrNull { !it.equals("Playlist", ignoreCase = true) } ?: parts.firstOrNull()
        }

        private fun extractRunsText(textObj: JsonObject?): String? {
            if (textObj == null) return null
            textObj.str("content")?.takeIf { it.isNotBlank() }?.let { return it }
            textObj.str("simpleText")?.takeIf { it.isNotBlank() }?.let { return it }
            val runs = textObj.arr("runs") ?: return null
            val sb = StringBuilder()
            for (i in 0 until runs.size) {
                sb.append(runs.objAt(i).str("text").orEmpty())
            }
            return sb.toString().trim().takeIf { it.isNotEmpty() }
        }

        private fun extractBestThumbnailUrl(container: JsonObject?): String {
            if (container == null) return ""
            val musicThumb = container.obj("thumbnail")
                .obj("musicThumbnailRenderer")
                .obj("thumbnail")
                .arr("thumbnails")
                ?: container.obj("thumbnail")
                    .obj("croppedSquareThumbnailRenderer")
                    .obj("thumbnail")
                    .arr("thumbnails")
                ?: container.obj("thumbnail")
                    .arr("thumbnails")
                ?: return ""
            if (musicThumb.size == 0) return ""
            return musicThumb.objAt(musicThumb.size - 1).str("url").orEmpty()
        }

        private fun extractNextContinuation(obj: JsonObject?): String? {
            val conts = obj.arr("continuations") ?: return null
            return conts.objAt(0)
                .obj("nextContinuationData")
                .str("continuation")
                ?.takeIf { it.isNotBlank() }
        }

        private fun extractContinuationItemToken(entry: JsonObject): String? {
            return entry.obj("continuationItemRenderer")
                .obj("continuationEndpoint")
                .obj("continuationCommand")
                .str("token")
                ?.takeIf { it.isNotBlank() }
        }

        private fun parseDurationSeconds(text: String?): Int? {
            val parts = text?.trim()?.split(":")?.mapNotNull { it.toIntOrNull() } ?: return null
            return when (parts.size) {
                2 -> parts[0] * 60 + parts[1]
                3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
                else -> null
            }
        }
    }
}
