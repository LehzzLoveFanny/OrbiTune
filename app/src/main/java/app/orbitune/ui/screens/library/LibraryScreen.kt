package app.orbitune.ui.screens.library

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import app.orbitune.core.YouTubeClientManager
import app.orbitune.data.local.LocalAudioRepository
import app.orbitune.data.model.DownloadTaskState
import app.orbitune.data.model.FollowedArtist
import app.orbitune.data.model.PlaylistUi
import app.orbitune.data.model.Track
import app.orbitune.data.model.UserAccountState
import app.orbitune.i18n.AppStrings
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import app.orbitune.ui.components.SectionHeader
import app.orbitune.ui.components.TrackListRow
import app.orbitune.ui.components.YTItemCarouselCard
import app.orbitune.ui.components.liquidGlassCard
import app.orbitune.ui.theme.LocalOrbiTuneColors
import coil.compose.AsyncImage
import com.lehzz.unduh.DownloadedSong
import com.lehzz.unduh.MusicDownloader
import com.maxrave.kotlinytmusicscraper.models.AlbumItem
import com.maxrave.kotlinytmusicscraper.models.PlaylistItem
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

enum class LibraryTab {
    ALL,
    DOWNLOADS,
    LOCAL,
    FAVORITES,
    PLAYLISTS,
    ARTISTS,
    HISTORY;

    fun label(s: AppStrings): String = when (this) {
        ALL -> s.libTabAll
        DOWNLOADS -> s.libTabDownloads
        LOCAL -> s.libTabLocal
        FAVORITES -> s.libTabFavorites
        PLAYLISTS -> s.libTabPlaylists
        ARTISTS -> s.libTabArtists
        HISTORY -> s.libTabHistory
    }
}

@Composable
fun LibraryScreen(
    ytManager: YouTubeClientManager,
    localAudioRepository: LocalAudioRepository,
    musicDownloader: MusicDownloader,
    accountState: UserAccountState,
    favorites: List<Track>,
    history: List<Track>,
    playlists: List<PlaylistUi>,
    downloads: List<DownloadedSong>,
    activeDownloads: Map<String, DownloadTaskState>,
    currentTrackId: String?,
    bottomContentPadding: Dp,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onDownload: (Track) -> Unit,
    onCancelDownload: (String) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onCreatePlaylist: () -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onOpenLocalPlaylist: (Long) -> Unit,
    onOpenYtPlaylist: (String) -> Unit,
    onClearHistory: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    modifier: Modifier = Modifier,
    onLongClickTrack: (Track) -> Unit = {},
    onCleanupDuplicates: (() -> Unit)? = null,
    followedArtists: List<FollowedArtist> = emptyList(),
    onUnfollowArtist: (String) -> Unit = {},
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf(LibraryTab.ALL) }
    var localTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var hasAudioPerm by remember { mutableStateOf(localAudioRepository.hasAudioPermission()) }
    var ytPlaylists by remember { mutableStateOf<List<PlaylistItem>>(emptyList()) }
    var radarReleases by remember { mutableStateOf<List<AlbumItem>>(emptyList()) }
    var isLoadingRadar by remember { mutableStateOf(false) }

    val audioPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val audioLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasAudioPerm = granted
        if (granted) {
            scope.launch {
                localTracks = localAudioRepository.loadLocalSongs(
                    unknownArtistFallback = s.unknownArtist,
                    localTitleFallback = s.localAudioTitleFallback,
                )
            }
        }
    }

    LaunchedEffect(hasAudioPerm, s) {
        if (hasAudioPerm) {
            localTracks = localAudioRepository.loadLocalSongs(
                unknownArtistFallback = s.unknownArtist,
                localTitleFallback = s.localAudioTitleFallback,
            )
        }
    }

    LaunchedEffect(accountState.isLoggedIn) {
        if (accountState.isLoggedIn) {
            ytManager.getLibraryPlaylists().onSuccess { ytPlaylists = it }
        } else {
            ytPlaylists = emptyList()
        }
    }

    LaunchedEffect(selectedTab, followedArtists.map { it.artistId }) {
        if (selectedTab == LibraryTab.ARTISTS && followedArtists.isNotEmpty() && radarReleases.isEmpty()) {
            isLoadingRadar = true
            val fetched = coroutineScope {
                followedArtists.take(5).map { artist ->
                    async {
                        ytManager.getArtist(artist.artistId).getOrNull()
                            ?.sections
                            ?.flatMap { it.items }
                            ?.filterIsInstance<AlbumItem>()
                            .orEmpty()
                    }
                }.awaitAll().flatten()
            }
            radarReleases = fetched
                .distinctBy { it.browseId }
                .sortedByDescending { it.year ?: 0 }
                .take(12)
            isLoadingRadar = false
        } else if (followedArtists.isEmpty()) {
            radarReleases = emptyList()
        }
    }

    val downloadedTracks = remember(downloads) {
        downloads.map { d ->
            Track(
                id = d.videoId,
                title = d.title,
                artist = d.artist,
                durationSec = d.durationSeconds,
                thumbnailUrl = "https://i.ytimg.com/vi/${d.videoId}/hqdefault.jpg",
            )
        }
    }
    val downloadedIds = remember(downloads) { downloads.mapTo(HashSet()) { it.videoId } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 12.dp)
            .testTag("library_screen"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = s.libraryTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                )
                Text(
                    text = formatLocalized(s.librarySummaryFmt, favorites.size, downloads.size, localTracks.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
            IconButton(
                onClick = onCreatePlaylist,
                modifier = Modifier.size(48.dp).testTag("library_create_playlist_button"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = s.libraryCreatePlaylistCd, tint = colors.accent)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LibraryTab.entries.forEach { tab ->
                FilterChip(
                    selected = tab == selectedTab,
                    onClick = { selectedTab = tab },
                    label = { Text(tab.label(s)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.accentSoft,
                        selectedLabelColor = colors.accent,
                    ),
                    modifier = Modifier.testTag("library_tab_${tab.name.lowercase()}"),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 6.dp, bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            when (selectedTab) {
                LibraryTab.ALL -> {
                    val combined = (downloadedTracks + favorites + localTracks).distinctBy { it.id }
                    if (combined.isNotEmpty()) {
                        item {
                            QuickPlayHeader(
                                countLabel = formatLocalized(s.libAllAvailableFmt, combined.size),
                                onPlayAll = { onPlayQueue(combined, 0) },
                                onShuffleAll = { onPlayQueue(combined.shuffled(), 0) },
                            )
                        }
                        itemsIndexed(combined, key = { _, t -> "all_${t.id}" }) { idx, track ->
                            TrackListRow(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                isDownloaded = track.id in downloadedIds,
                                downloadTask = activeDownloads[track.id],
                                onClick = { onPlayQueue(combined, idx) },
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
                            EmptyLibraryCard(
                                message = s.libAllEmptyMsg,
                                actionLabel = if (!hasAudioPerm) s.libScanLocalAudio else null,
                                onAction = { audioLauncher.launch(audioPerm) },
                            )
                        }
                    }
                }

                LibraryTab.DOWNLOADS -> {
                    item {
                        val sizeMb = String.format(java.util.Locale.US, "%.1f MB", musicDownloader.totalSizeBytes() / (1024f * 1024f))
                        Text(
                            text = formatLocalized(s.libDownloadsCacheFmt, sizeMb),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                        )
                    }

                    if (activeDownloads.isNotEmpty()) {
                        items(activeDownloads.values.toList(), key = { "dl_act_${it.videoId}" }) { task ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                shape = RoundedCornerShape(18.dp),
                                color = colors.surface,
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(task.title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(task.artist, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        if (task.progress >= 0f) {
                                            LinearProgressIndicator(progress = { task.progress }, modifier = Modifier.fillMaxWidth(), color = colors.accent)
                                        } else {
                                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = colors.accent)
                                        }
                                    }
                                    IconButton(onClick = { onCancelDownload(task.videoId) }) {
                                        Icon(Icons.Filled.Cancel, contentDescription = s.cancel, tint = colors.textSecondary)
                                    }
                                }
                            }
                        }
                    }

                    if (downloadedTracks.isEmpty() && activeDownloads.isEmpty()) {
                        item {
                            EmptyLibraryCard(message = s.libDownloadsEmpty)
                        }
                    } else {
                        itemsIndexed(downloadedTracks, key = { _, t -> "dl_${t.id}" }) { idx, track ->
                            TrackListRow(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                isDownloaded = true,
                                onClick = { onPlayQueue(downloadedTracks, idx) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onDeleteDownload = { onDeleteDownload(track.id) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                onLongClick = { onLongClickTrack(track) },
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                        }
                    }
                }

                LibraryTab.LOCAL -> {
                    if (!hasAudioPerm) {
                        item {
                            EmptyLibraryCard(
                                message = s.libLocalPermissionMsg,
                                actionLabel = s.libAllowAudioAccess,
                                onAction = { audioLauncher.launch(audioPerm) },
                            )
                        }
                    } else if (localTracks.isEmpty()) {
                        item {
                            EmptyLibraryCard(
                                message = s.libLocalEmpty,
                                actionLabel = s.libRescan,
                                onAction = {
                                    scope.launch {
                                        localTracks = localAudioRepository.loadLocalSongs(
                                            unknownArtistFallback = s.unknownArtist,
                                            localTitleFallback = s.localAudioTitleFallback,
                                        )
                                    }
                                },
                            )
                        }
                    } else {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                QuickPlayHeader(
                                    countLabel = formatLocalized(s.libLocalCountFmt, localTracks.size),
                                    onPlayAll = { onPlayQueue(localTracks, 0) },
                                    onShuffleAll = { onPlayQueue(localTracks.shuffled(), 0) },
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            localTracks = localAudioRepository.loadLocalSongs(
                                                unknownArtistFallback = s.unknownArtist,
                                                localTitleFallback = s.localAudioTitleFallback,
                                            )
                                        }
                                    },
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = s.libRescan, tint = colors.accent)
                                }
                            }
                        }
                        itemsIndexed(localTracks, key = { _, t -> "loc_${t.id}" }) { idx, track ->
                            TrackListRow(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                onClick = { onPlayQueue(localTracks, idx) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                onLongClick = { onLongClickTrack(track) },
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                        }
                    }
                }

                LibraryTab.FAVORITES -> {
                    if (favorites.isEmpty()) {
                        item { EmptyLibraryCard(message = s.libFavoritesEmpty) }
                    } else {
                        item {
                            QuickPlayHeader(
                                countLabel = formatLocalized(s.libFavoritesCountFmt, favorites.size),
                                onPlayAll = { onPlayQueue(favorites, 0) },
                                onShuffleAll = { onPlayQueue(favorites.shuffled(), 0) },
                            )
                        }
                        if (onCleanupDuplicates != null && favorites.size > 1) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    TextButton(
                                        onClick = onCleanupDuplicates,
                                        modifier = Modifier.testTag("cleanup_duplicates_favorites_button"),
                                    ) {
                                        Icon(
                                            Icons.Filled.CleaningServices,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(s.cleanDuplicatesAction, color = colors.accent)
                                    }
                                }
                            }
                        }
                        itemsIndexed(favorites, key = { _, t -> "fav_${t.id}" }) { idx, track ->
                            TrackListRow(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                isDownloaded = track.id in downloadedIds,
                                downloadTask = activeDownloads[track.id],
                                onClick = { onPlayQueue(favorites, idx) },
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

                LibraryTab.PLAYLISTS -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                s.libLocalPlaylistsTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            if (onCleanupDuplicates != null && playlists.isNotEmpty()) {
                                TextButton(
                                    onClick = onCleanupDuplicates,
                                    modifier = Modifier.testTag("cleanup_duplicates_playlists_button"),
                                ) {
                                    Icon(
                                        Icons.Filled.CleaningServices,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(s.cleanDuplicatesAction, color = colors.accent)
                                }
                            }
                            TextButton(onClick = onCreatePlaylist) { Text(s.libCreateNewShort, color = colors.accent) }
                        }
                    }

                    if (playlists.isEmpty()) {
                        item {
                            EmptyLibraryCard(
                                message = s.libPlaylistsEmpty,
                                actionLabel = s.libCreatePlaylist,
                                onAction = onCreatePlaylist,
                            )
                        }
                    } else {
                        items(playlists, key = { "pl_${it.id}" }) { pl ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .liquidGlassCard(cornerRadius = 18.dp, elevation = 4.dp)
                                    .clickable { onOpenLocalPlaylist(pl.id) }
                                    .testTag("local_playlist_${pl.id}"),
                                shape = RoundedCornerShape(18.dp),
                                color = Color.Transparent,
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(colors.accentSoft),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (!pl.coverUrl.isNullOrBlank()) {
                                            AsyncImage(model = pl.coverUrl, contentDescription = pl.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        } else {
                                            Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = colors.accent)
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pl.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                        Text(formatLocalized(s.libTrackCountFmt, pl.trackCount), style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                    }
                                    IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = s.libDeletePlaylistCd, tint = colors.textSecondary)
                                    }
                                }
                            }
                        }
                    }

                    if (accountState.isLoggedIn && ytPlaylists.isNotEmpty()) {
                        item {
                            Text(
                                text = s.libYtPlaylistsTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 4.dp),
                            )
                        }
                        items(ytPlaylists, key = { "ytpl_${it.id}" }) { pl ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .liquidGlassCard(cornerRadius = 18.dp, elevation = 4.dp)
                                    .clickable { onOpenYtPlaylist(pl.id) },
                                shape = RoundedCornerShape(18.dp),
                                color = Color.Transparent,
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AsyncImage(
                                        model = pl.thumbnail,
                                        contentDescription = pl.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)),
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pl.title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                        Text(pl.songCountText ?: "YouTube Music", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                    }
                                }
                            }
                        }
                    }
                }

                LibraryTab.ARTISTS -> {
                    if (followedArtists.isEmpty()) {
                        item {
                            EmptyLibraryCard(message = s.libArtistsEmpty)
                        }
                    } else {
                        if (isLoadingRadar) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = colors.accent)
                                    Text(s.releaseRadarTitle, style = MaterialTheme.typography.titleSmall, color = colors.textSecondary)
                                }
                            }
                        } else if (radarReleases.isNotEmpty()) {
                            item {
                                Column {
                                    SectionHeader(title = s.releaseRadarTitle)
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        items(radarReleases, key = { "radar_${it.browseId}" }) { album ->
                                            YTItemCarouselCard(
                                                item = album,
                                                onClick = { onOpenAlbum(album.browseId) },
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                            }
                        }

                        item {
                            Text(
                                text = formatLocalized(s.libArtistsCountFmt, followedArtists.size),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                            )
                        }

                        items(followedArtists, key = { "followed_art_${it.artistId}" }) { artist ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .liquidGlassCard(cornerRadius = 20.dp, elevation = 4.dp)
                                    .clickable { onOpenArtist(artist.artistId) }
                                    .testTag("followed_artist_${artist.artistId}"),
                                shape = RoundedCornerShape(20.dp),
                                color = Color.Transparent,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .background(colors.surfaceElevated)
                                            .border(1.dp, colors.divider, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (artist.thumbnailUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = artist.thumbnailUrl,
                                                contentDescription = artist.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Icon(Icons.Filled.Person, contentDescription = null, tint = colors.accent)
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = artist.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = artist.subscribers?.takeIf { it.isNotBlank() } ?: s.artistNoun,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IconButton(
                                        onClick = { onUnfollowArtist(artist.artistId) },
                                        modifier = Modifier.size(48.dp).testTag("unfollow_artist_${artist.artistId}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PersonRemove,
                                            contentDescription = s.followingArtist,
                                            tint = colors.textSecondary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                LibraryTab.HISTORY -> {
                    if (history.isEmpty()) {
                        item { EmptyLibraryCard(message = s.libHistoryEmpty) }
                    } else {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(formatLocalized(s.libHistoryCountFmt, history.size), style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                                TextButton(onClick = onClearHistory) { Text(s.clear, color = colors.accent) }
                            }
                        }
                        itemsIndexed(history, key = { _, t -> "h_${t.id}" }) { idx, track ->
                            TrackListRow(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                isDownloaded = track.id in downloadedIds,
                                downloadTask = activeDownloads[track.id],
                                onClick = { onPlayQueue(history, idx) },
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
}

@Composable
private fun QuickPlayHeader(
    countLabel: String,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = countLabel,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onShuffleAll,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.shuffle)
            }
            Button(
                onClick = onPlayAll,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.play)
            }
        }
    }
}

@Composable
private fun EmptyLibraryCard(
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = LocalOrbiTuneColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp)
            .liquidGlassCard(cornerRadius = 22.dp),
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = colors.accent, modifier = Modifier.size(36.dp))
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}
