package app.orbitune.ui.screens.detail

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.orbitune.core.YouTubeClientManager
import app.orbitune.data.db.LibraryRepository
import app.orbitune.data.model.DownloadTaskState
import app.orbitune.data.model.FollowedArtist
import app.orbitune.data.model.Track
import app.orbitune.data.model.UserAccountState
import app.orbitune.data.model.highResArtworkUrl
import app.orbitune.data.model.toTrack
import app.orbitune.data.model.toTrackOrNull
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.ui.components.OrbiTuneLogoLoader
import app.orbitune.ui.components.SectionHeader
import app.orbitune.ui.components.TrackListRow
import app.orbitune.ui.components.YTItemCarouselCard
import app.orbitune.ui.components.liquidGlassCard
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
    libraryRepository: LibraryRepository? = null,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var artistPage by remember(browseId) { mutableStateOf<ArtistPage?>(null) }
    var isLoading by remember(browseId) { mutableStateOf(true) }
    var errorMsg by remember(browseId) { mutableStateOf<String?>(null) }
    var retryKey by remember(browseId) { mutableStateOf(0) }
    var bioExpanded by remember(browseId) { mutableStateOf(false) }

    val followedLocally by (
        libraryRepository?.observeIsArtistFollowed(browseId)
            ?.collectAsStateWithLifecycle(initialValue = false)
            ?: remember { mutableStateOf(false) }
        )

    BackHandler(onBack = onBack)

    LaunchedEffect(browseId, retryKey) {
        isLoading = true
        errorMsg = null
        ytManager.getArtist(browseId)
            .onSuccess { artistPage = it }
            .onFailure { errorMsg = it.message ?: s.failedLoadArtist }
        isLoading = false
    }

    fun toggleFollow(page: ArtistPage) {
        scope.launch {
            val repo = libraryRepository
            val next = if (repo != null) {
                repo.toggleFollowArtist(
                    FollowedArtist(
                        artistId = browseId,
                        name = page.artist.title,
                        thumbnailUrl = page.artist.thumbnail,
                        subscribers = page.subscribers ?: page.view,
                    ),
                )
            } else {
                !followedLocally
            }
            if (accountState.isLoggedIn) {
                ytManager.setSubscribed(browseId, next)
            }
            Toast.makeText(
                context,
                if (next) s.artistFollowedToast else s.artistUnfollowedToast,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("artist_detail_screen"),
    ) {
        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    OrbiTuneLogoLoader(label = s.loadingArtist)
                }
            }
            errorMsg != null -> {
                Column(
                    modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.padding(8.dp).size(48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = colors.textPrimary)
                    }
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(errorMsg.orEmpty(), color = colors.textSecondary)
                            Button(
                                onClick = { retryKey++ },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Text(s.retry)
                            }
                        }
                    }
                }
            }
            artistPage != null -> {
                val page = artistPage!!
                val topSongs = remember(page) {
                    page.sections.flatMap { sec -> sec.items.mapNotNull { it.toTrackOrNull() } }.distinctBy { it.id }
                }
                val audienceText = listOfNotNull(
                    page.subscribers?.takeIf { it.isNotBlank() },
                    page.view?.takeIf { it.isNotBlank() },
                ).joinToString(" • ").ifBlank { s.artistMonthlyAudienceFallback }

                LazyColumn(
                    contentPadding = PaddingValues(bottom = bottomContentPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Full-bleed Hero Banner + Floating Liquid Glass Identity Card
                    item {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            AsyncImage(
                                model = highResArtworkUrl(page.artist.thumbnail, size = 1080),
                                contentDescription = page.artist.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(296.dp),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(296.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                colors.background.copy(alpha = 0.25f),
                                                Color.Transparent,
                                                colors.background.copy(alpha = 0.72f),
                                                colors.background,
                                            ),
                                        ),
                                    ),
                            )

                            // Overlaid Glass Header Bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .windowInsetsPadding(WindowInsets.statusBars)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = onBack,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .liquidGlassCard(cornerRadius = 24.dp, emphasized = true, elevation = 6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = s.back,
                                        tint = colors.textPrimary,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, page.artist.title)
                                            putExtra(
                                                Intent.EXTRA_TEXT,
                                                "${page.artist.title} — https://music.youtube.com/channel/$browseId",
                                            )
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, s.share))
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .liquidGlassCard(cornerRadius = 24.dp, emphasized = true, elevation = 6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Share,
                                        contentDescription = s.share,
                                        tint = colors.textPrimary,
                                    )
                                }
                            }

                            // Floating Liquid Glass Identity & Controls Card
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 212.dp, start = 16.dp, end = 16.dp)
                                    .liquidGlassCard(cornerRadius = 28.dp, emphasized = true, highlighted = true)
                                    .padding(18.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    AsyncImage(
                                        model = page.artist.thumbnail,
                                        contentDescription = page.artist.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(58.dp)
                                            .clip(CircleShape)
                                            .border(1.5.dp, colors.accent.copy(alpha = 0.6f), CircleShape),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = page.artist.title,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = audienceText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Button(
                                        onClick = { toggleFollow(page) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (followedLocally) colors.accentSoft else colors.accent,
                                            contentColor = if (followedLocally) colors.accent else Color.White,
                                        ),
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("artist_follow_button"),
                                    ) {
                                        Icon(
                                            imageVector = if (followedLocally) Icons.Filled.Check else Icons.Filled.PersonAdd,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (followedLocally) s.followingArtist else s.followArtist,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            if (topSongs.isNotEmpty()) {
                                                onPlayQueue(topSongs.shuffled(), 0)
                                            }
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .liquidGlassCard(cornerRadius = 24.dp, elevation = 3.dp)
                                            .testTag("artist_shuffle_button"),
                                    ) {
                                        Icon(Icons.Filled.Shuffle, contentDescription = s.shuffle, tint = colors.textPrimary)
                                    }

                                    IconButton(
                                        onClick = {
                                            val radioEp = page.artist.radioEndpoint
                                            if (radioEp != null) {
                                                scope.launch {
                                                    val radioTracks = ytManager.youtube.next(radioEp).getOrNull()
                                                        ?.items
                                                        ?.map { it.toTrack() }
                                                        .orEmpty()
                                                    if (radioTracks.isNotEmpty()) {
                                                        onPlayQueue(radioTracks, 0)
                                                    } else if (topSongs.isNotEmpty()) {
                                                        onPlayQueue(topSongs.shuffled(), 0)
                                                    }
                                                }
                                            } else if (topSongs.isNotEmpty()) {
                                                onPlayQueue(topSongs.shuffled(), 0)
                                            }
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .liquidGlassCard(cornerRadius = 24.dp, elevation = 3.dp)
                                            .testTag("artist_radio_button"),
                                    ) {
                                        Icon(Icons.Filled.Radio, contentDescription = s.artistRadioAction, tint = colors.accent)
                                    }
                                }
                            }
                        }
                    }

                    // Expandable Liquid Glass About Card
                    if (!page.description.isNullOrBlank() || !page.subscribers.isNullOrBlank() || !page.view.isNullOrBlank()) {
                        item {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .liquidGlassCard(cornerRadius = 22.dp, elevation = 4.dp)
                                    .clickable { bioExpanded = !bioExpanded }
                                    .animateContentSize()
                                    .testTag("artist_about_card"),
                                shape = RoundedCornerShape(22.dp),
                                color = Color.Transparent,
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = s.artistAboutTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary,
                                        )
                                        if (!page.description.isNullOrBlank()) {
                                            Icon(
                                                imageVector = if (bioExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                                contentDescription = null,
                                                tint = colors.textSecondary,
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = audienceText,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.accent,
                                    )
                                    if (!page.description.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = page.description.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                            maxLines = if (bioExpanded) 24 else 3,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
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
                            item(key = "art_songs_card_${section.title}") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp)
                                        .liquidGlassCard(cornerRadius = 22.dp, elevation = 4.dp)
                                        .padding(vertical = 6.dp),
                                ) {
                                    songItems.forEachIndexed { idx, track ->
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
                                            modifier = Modifier.padding(horizontal = 4.dp),
                                        )
                                    }
                                }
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
