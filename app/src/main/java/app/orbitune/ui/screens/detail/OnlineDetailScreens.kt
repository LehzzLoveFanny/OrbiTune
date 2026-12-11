package app.orbitune.ui.screens.detail

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.orbitune.core.YouTubeClientManager
import app.orbitune.data.model.DownloadTaskState
import app.orbitune.data.model.Track
import app.orbitune.data.model.UserAccountState
import app.orbitune.data.model.toTrack
import app.orbitune.data.model.toTrackOrNull
import app.orbitune.i18n.LocalAppStrings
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
import com.maxrave.kotlinytmusicscraper.pages.AlbumPage
import com.maxrave.kotlinytmusicscraper.pages.ArtistPage
import kotlinx.coroutines.launch

@Composable
fun AlbumDetailScreen(
    browseId: String,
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
    var albumPage by remember(browseId) { mutableStateOf<AlbumPage?>(null) }
    var isLoading by remember(browseId) { mutableStateOf(true) }
    var errorMsg by remember(browseId) { mutableStateOf<String?>(null) }

    BackHandler(onBack = onBack)

    LaunchedEffect(browseId) {
        isLoading = true
        errorMsg = null
        ytManager.getAlbum(browseId)
            .onSuccess { albumPage = it }
            .onFailure { errorMsg = it.message ?: s.failedLoadAlbum }
        isLoading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag("album_detail_screen"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = colors.textPrimary)
            }
            Text(s.albumNoun, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.textPrimary)
        }

        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    OrbiTuneLogoLoader(label = s.loadingAlbum)
                }
            }
            errorMsg != null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(errorMsg.orEmpty(), color = colors.textSecondary)
                }
            }
            albumPage != null -> {
                val page = albumPage!!
                val tracks = remember(page) { page.songs.map { it.toTrack() } }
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
                                model = page.album.thumbnail,
                                contentDescription = page.album.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(196.dp).clip(RoundedCornerShape(24.dp)),
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(page.album.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            Text(
                                text = page.album.artists?.joinToString(", ") { it.name }.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.accent,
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

                    itemsIndexed(tracks, key = { idx, t -> "alb_${idx}_${t.id}" }) { idx, track ->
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
                }
            }
        }
    }
}

@Composable
fun ArtistDetailScreen(
    browseId: String,
    ytManager: YouTubeClientManager,
    accountState: UserAccountState,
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var artistPage by remember(browseId) { mutableStateOf<ArtistPage?>(null) }
    var isLoading by remember(browseId) { mutableStateOf(true) }
    var errorMsg by remember(browseId) { mutableStateOf<String?>(null) }
    var subscribed by remember(browseId) { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    LaunchedEffect(browseId) {
        isLoading = true
        errorMsg = null
        ytManager.getArtist(browseId)
            .onSuccess { artistPage = it }
            .onFailure { errorMsg = it.message ?: s.failedLoadArtist }
        isLoading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag("artist_detail_screen"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = colors.textPrimary)
            }
            Text(s.artistNoun, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.textPrimary)
        }

        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    OrbiTuneLogoLoader(label = s.loadingArtist)
                }
            }
            errorMsg != null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(errorMsg.orEmpty(), color = colors.textSecondary)
                }
            }
            artistPage != null -> {
                val page = artistPage!!
                LazyColumn(
                    contentPadding = PaddingValues(bottom = bottomContentPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AsyncImage(
                                model = page.artist.thumbnail,
                                contentDescription = page.artist.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(144.dp).clip(CircleShape),
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(page.artist.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            if (!page.subscribers.isNullOrBlank()) {
                                Text(page.subscribers.orEmpty(), style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            }
                            if (accountState.isLoggedIn) {
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = {
                                        val next = !subscribed
                                        subscribed = next
                                        scope.launch {
                                            ytManager.setSubscribed(browseId, next)
                                                .onFailure {
                                                    subscribed = !next
                                                    Toast.makeText(context, s.failedUpdateSubscription, Toast.LENGTH_SHORT).show()
                                                }
                                        }
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                ) {
                                    Text(if (subscribed) s.subscribed else s.subscribe)
                                }
                            }
                        }
                    }

                    page.sections.forEach { section ->
                        item {
                            SectionHeader(
                                title = section.title,
                                actionLabel = if (section.moreEndpoint != null) s.seeAll else null,
                                onActionClick = section.moreEndpoint?.let { ep -> { onOpenBrowse(ep) } },
                            )
                        }
                        val songItems = section.items.mapNotNull { it.toTrackOrNull() }
                        if (songItems.isNotEmpty() && section.items.firstOrNull() is SongItem) {
                            itemsIndexed(songItems, key = { idx, t -> "art_${section.title}_${idx}_${t.id}" }) { idx, track ->
                                TrackListRow(
                                    track = track,
                                    isCurrent = track.id == currentTrackId,
                                    isDownloaded = track.id in downloadedIds,
                                    downloadTask = activeDownloads[track.id],
                                    onClick = { onPlayQueue(songItems, idx) },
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
                        } else {
                            item {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(section.items, key = { "art_c_${section.title}_${it.id}" }) { item ->
                                        val trackOrNull = item.toTrackOrNull()
                                        YTItemCarouselCard(
                                            item = item,
                                            onClick = {
                                                when (item) {
                                                    is AlbumItem -> onOpenAlbum(item.browseId)
                                                    is ArtistItem -> onOpenArtist(item.id)
                                                    is PlaylistItem -> onOpenPlaylist(item.id)
                                                    is SongItem, is VideoItem -> {
                                                        item.toTrackOrNull()?.let { onPlayQueue(listOf(it), 0) }
                                                    }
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
}
