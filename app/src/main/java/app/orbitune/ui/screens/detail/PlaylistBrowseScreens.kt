package app.orbitune.ui.screens.detail

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.orbitune.core.YouTubeClientManager
import app.orbitune.data.db.LibraryRepository
import app.orbitune.data.model.DownloadTaskState
import app.orbitune.data.model.Track
import app.orbitune.data.model.toTrack
import app.orbitune.data.model.toTrackOrNull
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import app.orbitune.ui.components.OrbiTuneLogoLoader
import app.orbitune.ui.components.SectionHeader
import app.orbitune.ui.components.TrackListRow
import app.orbitune.ui.components.YTItemCarouselCard
import app.orbitune.ui.theme.LocalOrbiTuneColors
import coil.compose.AsyncImage
import com.maxrave.kotlinytmusicscraper.models.AlbumItem
import com.maxrave.kotlinytmusicscraper.models.ArtistItem
import com.maxrave.kotlinytmusicscraper.models.BrowseEndpoint
import com.maxrave.kotlinytmusicscraper.models.PlaylistItem
import com.maxrave.kotlinytmusicscraper.models.SongItem
import com.maxrave.kotlinytmusicscraper.models.VideoItem
import com.maxrave.kotlinytmusicscraper.pages.BrowseResult
import com.maxrave.kotlinytmusicscraper.pages.PlaylistPage
import kotlinx.coroutines.launch

@Composable
fun PlaylistDetailScreen(
    playlistId: String,
    ytManager: YouTubeClientManager,
    currentTrackId: String?,
    downloadedIds: Set<String>,
    activeDownloads: Map<String, DownloadTaskState>,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onDownload: (Track) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onLongClickTrack: (Track) -> Unit = {},
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    var page by remember(playlistId) { mutableStateOf<PlaylistPage?>(null) }
    var tracks by remember(playlistId) { mutableStateOf<List<Track>>(emptyList()) }
    var continuation by remember(playlistId) { mutableStateOf<String?>(null) }
    var isLoading by remember(playlistId) { mutableStateOf(true) }
    var isLoadingMore by remember(playlistId) { mutableStateOf(false) }
    var errorMsg by remember(playlistId) { mutableStateOf<String?>(null) }
    var retryKey by remember(playlistId) { mutableStateOf(0) }

    BackHandler(onBack = onBack)

    LaunchedEffect(playlistId, retryKey) {
        isLoading = true
        errorMsg = null
        ytManager.getPlaylist(playlistId)
            .onSuccess { res ->
                page = res
                tracks = res.songs.map { it.toTrack() }
                continuation = res.songsContinuation ?: res.continuation
            }
            .onFailure { errorMsg = it.message ?: s.failedLoadPlaylist }
        isLoading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag("playlist_detail_screen"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = colors.textPrimary)
            }
            Text(s.playlistNoun, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.textPrimary)
        }

        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    OrbiTuneLogoLoader(label = s.loadingPlaylist)
                }
            }
            errorMsg != null -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(errorMsg.orEmpty(), color = colors.textSecondary)
                        Button(
                            onClick = { retryKey++ },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.testTag("playlist_retry_button"),
                        ) {
                            Text(s.retry)
                        }
                    }
                }
            }
            page != null -> {
                val p = page!!
                LazyColumn(
                    contentPadding = PaddingValues(bottom = bottomContentPadding),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AsyncImage(
                                model = p.playlist.thumbnail,
                                contentDescription = p.playlist.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(188.dp).clip(RoundedCornerShape(24.dp)),
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(p.playlist.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            Text(
                                text = listOfNotNull(p.playlist.author?.name, p.playlist.songCountText).joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { if (tracks.isNotEmpty()) onPlayQueue(tracks, 0) },
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                                    shape = RoundedCornerShape(16.dp),
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(s.play)
                                }
                                OutlinedButton(
                                    onClick = { if (tracks.isNotEmpty()) onPlayQueue(tracks.shuffled(), 0) },
                                    shape = RoundedCornerShape(16.dp),
                                ) {
                                    Icon(Icons.Filled.Shuffle, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(s.shuffle)
                                }
                                IconButton(
                                    onClick = { tracks.forEach(onDownload) },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(Icons.Filled.Download, contentDescription = s.downloadAllCd, tint = colors.accent)
                                }
                            }
                        }
                    }

                    itemsIndexed(tracks, key = { idx, t -> "pl_${idx}_${t.id}" }) { idx, track ->
                        TrackListRow(
                            track = track,
                            isCurrent = track.id == currentTrackId,
                            isDownloaded = track.id in downloadedIds,
                            downloadTask = activeDownloads[track.id],
                            onClick = { onPlayQueue(tracks, idx) },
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
                    }

                    if (!continuation.isNullOrBlank()) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                OutlinedButton(
                                    onClick = {
                                        val token = continuation ?: return@OutlinedButton
                                        if (isLoadingMore) return@OutlinedButton
                                        isLoadingMore = true
                                        scope.launch {
                                            ytManager.getPlaylistContinuation(token)
                                                .onSuccess { more ->
                                                    tracks = tracks + more.songs.map { it.toTrack() }
                                                    continuation = more.continuation
                                                }
                                            isLoadingMore = false
                                        }
                                    },
                                    enabled = !isLoadingMore,
                                ) {
                                    Text(if (isLoadingMore) s.loading else s.loadNextSongs)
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
fun BrowseDetailScreen(
    endpoint: BrowseEndpoint,
    ytManager: YouTubeClientManager,
    currentTrackId: String?,
    downloadedIds: Set<String>,
    activeDownloads: Map<String, DownloadTaskState>,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onDownload: (Track) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onOpenBrowse: (BrowseEndpoint) -> Unit,
    onLongClickTrack: (Track) -> Unit = {},
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    var browseResult by remember(endpoint) { mutableStateOf<BrowseResult?>(null) }
    var isLoading by remember(endpoint) { mutableStateOf(true) }

    BackHandler(onBack = onBack)

    LaunchedEffect(endpoint) {
        isLoading = true
        ytManager.getBrowse(endpoint).onSuccess { browseResult = it }
        isLoading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = colors.textPrimary)
            }
            Text(
                text = browseResult?.title ?: s.exploreTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
            )
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                OrbiTuneLogoLoader(label = s.loadingCategory)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                browseResult?.items.orEmpty().forEach { section ->
                    if (!section.title.isNullOrBlank()) {
                        item { SectionHeader(title = section.title.orEmpty()) }
                    }
                    if (section.moods.isNotEmpty()) {
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(section.moods, key = { "bm_${it.title}" }) { mood ->
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { onOpenBrowse(mood.endpoint) },
                                        color = colors.surface,
                                    ) {
                                        Row(modifier = Modifier.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Box(modifier = Modifier.width(6.dp).height(40.dp).background(Color(mood.stripeColor)))
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(mood.title, color = colors.textPrimary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    val songTracks = section.items.mapNotNull { it.toTrackOrNull() }
                    if (songTracks.isNotEmpty() && section.items.all { it is SongItem || it is VideoItem }) {
                        itemsIndexed(songTracks, key = { idx, t -> "br_${idx}_${t.id}" }) { idx, track ->
                            TrackListRow(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                isDownloaded = track.id in downloadedIds,
                                downloadTask = activeDownloads[track.id],
                                onClick = { onPlayQueue(songTracks, idx) },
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
                        }
                    } else if (section.items.isNotEmpty()) {
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(section.items, key = { "brc_${it.id}" }) { item ->
                                    val trackOrNull = item.toTrackOrNull()
                                    YTItemCarouselCard(
                                        item = item,
                                        onClick = {
                                            when (item) {
                                                is AlbumItem -> onOpenAlbum(item.browseId)
                                                is ArtistItem -> onOpenArtist(item.id)
                                                is PlaylistItem -> onOpenPlaylist(item.id)
                                                is SongItem, is VideoItem -> item.toTrackOrNull()?.let { onPlayQueue(listOf(it), 0) }
                                            }
                                        },
                                        onLongClick = trackOrNull?.let { t -> { onLongClickTrack(t) } },
                                    )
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
fun LocalPlaylistDetailScreen(
    playlistId: Long,
    libraryRepository: LibraryRepository,
    currentTrackId: String?,
    downloadedIds: Set<String>,
    activeDownloads: Map<String, DownloadTaskState>,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onDownload: (Track) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onRequestRename: (Long, String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onLongClickTrack: (Track) -> Unit = {},
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playlist by libraryRepository.observePlaylist(playlistId).collectAsStateWithLifecycle(initialValue = null)
    val tracks by libraryRepository.observePlaylistTracks(playlistId).collectAsStateWithLifecycle(initialValue = emptyList())

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag("local_playlist_detail_screen"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = colors.textPrimary)
                }
                Text(
                    text = playlist?.name ?: s.playlistNoun,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (tracks.size > 1) {
                    IconButton(
                        onClick = {
                            scope.launch {
                                val removed = libraryRepository.cleanupDuplicates()
                                val msg = if (removed > 0) {
                                    formatLocalized(s.duplicatesCleanedFmt, removed)
                                } else {
                                    s.noDuplicatesFoundToast
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.size(48.dp).testTag("local_playlist_cleanup_button"),
                    ) {
                        Icon(Icons.Filled.CleaningServices, contentDescription = s.cleanDuplicatesAction, tint = colors.accent)
                    }
                }
                IconButton(
                    onClick = { playlist?.let { onRequestRename(it.id, it.name) } },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = s.renamePlaylistCd, tint = colors.accent)
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { if (tracks.isNotEmpty()) onPlayQueue(tracks, 0) },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(formatLocalized(s.playCountFmt, tracks.size))
                    }
                    OutlinedButton(
                        onClick = { if (tracks.isNotEmpty()) onPlayQueue(tracks.shuffled(), 0) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.Shuffle, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.shuffle)
                    }
                }
            }

            itemsIndexed(tracks, key = { _, t -> "lpl_${t.id}" }) { idx, track ->
                TrackListRow(
                    track = track,
                    isCurrent = track.id == currentTrackId,
                    isDownloaded = track.id in downloadedIds,
                    downloadTask = activeDownloads[track.id],
                    onClick = { onPlayQueue(tracks, idx) },
                    onPlayNext = { onPlayNext(track) },
                    onAddToQueue = { onAddToQueue(track) },
                    onDownload = { onDownload(track) },
                    onDeleteDownload = { onDeleteDownload(track.id) },
                    onOpenArtist = onOpenArtist,
                    onOpenAlbum = onOpenAlbum,
                    onLongClick = { onLongClickTrack(track) },
                    extraActions = { dismiss ->
                        if (idx > 0) {
                            DropdownMenuItem(
                                text = { Text(s.moveUp) },
                                leadingIcon = { Icon(Icons.Filled.ArrowUpward, contentDescription = null) },
                                onClick = {
                                    dismiss()
                                    scope.launch { libraryRepository.moveTrackInPlaylist(playlistId, idx, idx - 1) }
                                },
                            )
                        }
                        if (idx < tracks.lastIndex) {
                            DropdownMenuItem(
                                text = { Text(s.moveDown) },
                                leadingIcon = { Icon(Icons.Filled.ArrowDownward, contentDescription = null) },
                                onClick = {
                                    dismiss()
                                    scope.launch { libraryRepository.moveTrackInPlaylist(playlistId, idx, idx + 1) }
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(s.removeFromPlaylist) },
                            leadingIcon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null) },
                            onClick = {
                                dismiss()
                                scope.launch { libraryRepository.removeTrackFromPlaylist(playlistId, track.id) }
                            },
                        )
                    },
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        }
    }
}
