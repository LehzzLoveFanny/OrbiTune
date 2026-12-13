package app.orbitune.ui.screens.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import java.util.Locale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.orbitune.core.YouTubeClientManager
import app.orbitune.data.db.LibraryRepository
import app.orbitune.data.model.DownloadTaskState
import app.orbitune.data.model.Track
import app.orbitune.data.model.toTrackOrNull
import app.orbitune.i18n.AppStrings
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import androidx.compose.ui.graphics.Color
import app.orbitune.ui.components.OrbiTuneLogoLoader
import app.orbitune.ui.components.TrackListRow
import app.orbitune.ui.components.liquidGlassCard
import app.orbitune.ui.theme.LocalOrbiTuneColors
import coil.compose.AsyncImage
import com.maxrave.kotlinytmusicscraper.YouTube
import com.maxrave.kotlinytmusicscraper.models.AlbumItem
import com.maxrave.kotlinytmusicscraper.models.ArtistItem
import com.maxrave.kotlinytmusicscraper.models.PlaylistItem
import com.maxrave.kotlinytmusicscraper.models.SearchSuggestions
import com.maxrave.kotlinytmusicscraper.models.SongItem
import com.maxrave.kotlinytmusicscraper.models.VideoItem
import com.maxrave.kotlinytmusicscraper.models.YTItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class SearchCategory(val filter: YouTube.SearchFilter) {
    SONGS(YouTube.SearchFilter.FILTER_SONG),
    VIDEOS(YouTube.SearchFilter.FILTER_VIDEO),
    ALBUMS(YouTube.SearchFilter.FILTER_ALBUM),
    ARTISTS(YouTube.SearchFilter.FILTER_ARTIST),
    PLAYLISTS(YouTube.SearchFilter.FILTER_COMMUNITY_PLAYLIST);

    fun label(s: AppStrings): String = when (this) {
        SONGS -> s.searchCatSongs
        VIDEOS -> s.searchCatVideos
        ALBUMS -> s.searchCatAlbums
        ARTISTS -> s.searchCatArtists
        PLAYLISTS -> s.searchCatPlaylists
    }
}

@Composable
fun SearchScreen(
    ytManager: YouTubeClientManager,
    libraryRepository: LibraryRepository,
    searchHistory: List<String>,
    currentTrackId: String?,
    downloadedIds: Set<String>,
    activeDownloads: Map<String, DownloadTaskState>,
    bottomContentPadding: Dp,
    onPlayTrack: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onDownload: (Track) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    modifier: Modifier = Modifier,
    onLongClickTrack: (Track) -> Unit = {},
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current

    var query by remember { mutableStateOf("") }
    var submittedQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(SearchCategory.SONGS) }
    var suggestions by remember { mutableStateOf<SearchSuggestions?>(null) }
    var results by remember { mutableStateOf<List<YTItem>>(emptyList()) }
    var continuation by remember { mutableStateOf<String?>(null) }
    var isSearching by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }

    fun executeSearch(targetQuery: String, category: SearchCategory = selectedCategory) {
        val clean = targetQuery.trim()
        if (clean.isEmpty()) return
        query = clean
        submittedQuery = clean
        keyboard?.hide()
        scope.launch {
            libraryRepository.addSearchQuery(clean)
            isSearching = true
            searchError = null
            ytManager.search(clean, category.filter)
                .onSuccess { res ->
                    results = res.items
                    continuation = res.continuation
                }
                .onFailure {
                    searchError = it.message ?: s.searchFailed
                }
            isSearching = false
        }
    }

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                executeSearch(spoken)
            }
        }
    }

    LaunchedEffect(query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            suggestions = null
            if (submittedQuery.isNotEmpty()) {
                submittedQuery = ""
                results = emptyList()
                continuation = null
            }
            return@LaunchedEffect
        }
        if (trimmed != submittedQuery) {
            delay(300L)
            ytManager.getSearchSuggestions(trimmed)
                .onSuccess { suggestions = it }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 12.dp)
            .testTag("search_screen"),
    ) {
        Text(
            text = s.searchTitle,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
        )

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(s.searchPlaceholder) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                query = ""
                                submittedQuery = ""
                                results = emptyList()
                                suggestions = null
                            },
                        ) {
                            Icon(Icons.Filled.Clear, contentDescription = s.searchClearTextCd)
                        }
                    }
                    IconButton(
                        onClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                )
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                                putExtra(RecognizerIntent.EXTRA_PROMPT, s.searchPlaceholder)
                            }
                            runCatching { voiceSearchLauncher.launch(intent) }
                                .onFailure {
                                    Toast.makeText(context, s.searchFailed, Toast.LENGTH_SHORT).show()
                                }
                        },
                        modifier = Modifier.testTag("search_voice_button"),
                    ) {
                        Icon(Icons.Filled.Mic, contentDescription = s.voiceSearchCd, tint = colors.accent)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(22.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.accent,
                unfocusedBorderColor = colors.divider,
                focusedContainerColor = colors.surface,
                unfocusedContainerColor = colors.surface,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { executeSearch(query) }),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp)
                .testTag("search_input"),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SearchCategory.entries.forEach { cat ->
                val selected = cat == selectedCategory
                FilterChip(
                    selected = selected,
                    onClick = {
                        selectedCategory = cat
                        if (submittedQuery.isNotBlank()) {
                            executeSearch(submittedQuery, cat)
                        }
                    },
                    label = { Text(cat.label(s)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.accentSoft,
                        selectedLabelColor = colors.accent,
                    ),
                    modifier = Modifier.testTag("search_filter_${cat.name.lowercase()}"),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 6.dp, bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            when {
                isSearching -> {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(240.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            OrbiTuneLogoLoader(size = 64.dp, label = formatLocalized(s.searchingFmt, submittedQuery))
                        }
                    }
                }

                submittedQuery.isBlank() && query.isNotBlank() && suggestions != null -> {
                    val sug = suggestions!!
                    items(sug.queries, key = { "sug_$it" }) { q ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { executeSearch(q) }
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(text = q, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
                        }
                    }
                    items(sug.recommendedItems, key = { "rec_${it.id}" }) { item ->
                        SearchYTItemRow(
                            item = item,
                            currentTrackId = currentTrackId,
                            downloadedIds = downloadedIds,
                            activeDownloads = activeDownloads,
                            onPlayTrack = onPlayTrack,
                            onPlayNext = onPlayNext,
                            onAddToQueue = onAddToQueue,
                            onDownload = onDownload,
                            onDeleteDownload = onDeleteDownload,
                            onAddToPlaylist = onAddToPlaylist,
                            onOpenAlbum = onOpenAlbum,
                            onOpenArtist = onOpenArtist,
                            onOpenPlaylist = onOpenPlaylist,
                            onLongClickTrack = onLongClickTrack,
                        )
                    }
                }

                submittedQuery.isBlank() -> {
                    if (searchHistory.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = s.searchHistoryTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                )
                                TextButton(onClick = { scope.launch { libraryRepository.clearSearchHistory() } }) {
                                    Text(s.searchClearAll, color = colors.accent)
                                }
                            }
                        }
                        items(searchHistory, key = { "hist_q_$it" }) { hq ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { executeSearch(hq) }
                                    .padding(horizontal = 18.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Filled.History, contentDescription = null, tint = colors.textSecondary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = hq,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.textPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { scope.launch { libraryRepository.deleteSearchQuery(hq) } },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(Icons.Filled.Clear, contentDescription = s.searchDeleteHistoryCd, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    } else {
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(40.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = s.searchEmptyPrompt,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary,
                                )
                            }
                        }
                    }
                }

                searchError != null -> {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(text = searchError.orEmpty(), color = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { executeSearch(submittedQuery) },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                            ) {
                                Text(s.retry)
                            }
                        }
                    }
                }

                results.isEmpty() -> {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(40.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = formatLocalized(s.searchNoResultsFmt, submittedQuery),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }

                else -> {
                    val topResult = results.first()
                    item(key = "top_result_${topResult.type}_${topResult.id}") {
                        SearchTopResultCard(
                            item = topResult,
                            onPlayTrack = onPlayTrack,
                            onOpenAlbum = onOpenAlbum,
                            onOpenArtist = onOpenArtist,
                            onOpenPlaylist = onOpenPlaylist,
                        )
                    }

                    items(results.drop(1), key = { "res_${it.type}_${it.id}" }) { item ->
                        SearchYTItemRow(
                            item = item,
                            currentTrackId = currentTrackId,
                            downloadedIds = downloadedIds,
                            activeDownloads = activeDownloads,
                            onPlayTrack = onPlayTrack,
                            onPlayNext = onPlayNext,
                            onAddToQueue = onAddToQueue,
                            onDownload = onDownload,
                            onDeleteDownload = onDeleteDownload,
                            onAddToPlaylist = onAddToPlaylist,
                            onOpenAlbum = onOpenAlbum,
                            onOpenArtist = onOpenArtist,
                            onOpenPlaylist = onOpenPlaylist,
                            onLongClickTrack = onLongClickTrack,
                        )
                    }

                    if (!continuation.isNullOrBlank()) {
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val token = continuation ?: return@OutlinedButton
                                        if (isLoadingMore) return@OutlinedButton
                                        isLoadingMore = true
                                        scope.launch {
                                            ytManager.searchContinuation(token)
                                                .onSuccess { more ->
                                                    val existing = results.mapTo(HashSet()) { it.id }
                                                    results = results + more.items.filterNot { it.id in existing }
                                                    continuation = more.continuation
                                                }
                                            isLoadingMore = false
                                        }
                                    },
                                    enabled = !isLoadingMore,
                                    shape = RoundedCornerShape(16.dp),
                                ) {
                                    Text(if (isLoadingMore) s.loading else s.loadMore)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchYTItemRow(
    item: YTItem,
    currentTrackId: String?,
    downloadedIds: Set<String>,
    activeDownloads: Map<String, DownloadTaskState>,
    onPlayTrack: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onDownload: (Track) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onLongClickTrack: (Track) -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val track = item.toTrackOrNull()
    if (track != null) {
        TrackListRow(
            track = track,
            isCurrent = track.id == currentTrackId,
            isDownloaded = track.id in downloadedIds,
            downloadTask = activeDownloads[track.id],
            onClick = { onPlayTrack(track) },
            onPlayNext = { onPlayNext(track) },
            onAddToQueue = { onAddToQueue(track) },
            onDownload = { onDownload(track) },
            onDeleteDownload = { onDeleteDownload(track.id) },
            onAddToPlaylist = { onAddToPlaylist(track) },
            onOpenArtist = onOpenArtist,
            onOpenAlbum = onOpenAlbum,
            onLongClick = { onLongClickTrack(track) },
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    } else {
        val subtitle = when (item) {
            is AlbumItem -> "${s.albumNoun} • ${item.artists?.joinToString(", ") { it.name }.orEmpty()}"
            is ArtistItem -> "${s.artistNoun} • ${item.subscribers ?: ""}".trimEnd(' ', '•')
            is PlaylistItem -> "${s.playlistNoun} • ${item.author?.name ?: item.songCountText ?: ""}".trimEnd(' ', '•')
            else -> ""
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 3.dp)
                .liquidGlassCard(cornerRadius = 18.dp, elevation = 3.dp)
                .clickable {
                    when (item) {
                        is AlbumItem -> onOpenAlbum(item.browseId)
                        is ArtistItem -> onOpenArtist(item.id)
                        is PlaylistItem -> onOpenPlaylist(item.id)
                        else -> Unit
                    }
                },
            color = Color.Transparent,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(if (item is ArtistItem) CircleShape else RoundedCornerShape(14.dp))
                        .background(colors.surfaceElevated)
                        .border(0.6.dp, colors.divider, if (item is ArtistItem) CircleShape else RoundedCornerShape(14.dp)),
                ) {
                    AsyncImage(
                        model = item.thumbnail,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchTopResultCard(
    item: YTItem,
    onPlayTrack: (Track) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val track = item.toTrackOrNull()
    val isArtist = item is ArtistItem

    val subtitle = when (item) {
        is SongItem -> "${s.songNoun} • ${item.artists.joinToString(", ") { it.name }}"
        is VideoItem -> "${s.musicVideoNoun} • ${item.artists.joinToString(", ") { it.name }}"
        is AlbumItem -> "${s.albumNoun} • ${item.artists?.joinToString(", ") { it.name }.orEmpty()}"
        is ArtistItem -> "${s.artistNoun} • ${item.subscribers.orEmpty()}".trimEnd(' ', '•')
        is PlaylistItem -> "${s.playlistNoun} • ${item.author?.name ?: item.songCountText.orEmpty()}".trimEnd(' ', '•')
    }

    fun activate() {
        when (item) {
            is SongItem, is VideoItem -> track?.let(onPlayTrack)
            is AlbumItem -> onOpenAlbum(item.browseId)
            is ArtistItem -> onOpenArtist(item.id)
            is PlaylistItem -> onOpenPlaylist(item.id)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .liquidGlassCard(cornerRadius = 24.dp, emphasized = true, highlighted = true)
            .clickable { activate() }
            .testTag("search_top_result_card"),
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = s.topResultTitle,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = colors.accent,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(if (isArtist) CircleShape else RoundedCornerShape(18.dp))
                        .background(colors.surfaceElevated)
                        .border(
                            1.dp,
                            colors.divider,
                            if (isArtist) CircleShape else RoundedCornerShape(18.dp),
                        ),
                ) {
                    AsyncImage(
                        model = item.thumbnail,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { activate() },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    if (track != null) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = s.play, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(s.play, fontWeight = FontWeight.SemiBold)
                    } else {
                        Text(s.openAction, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
