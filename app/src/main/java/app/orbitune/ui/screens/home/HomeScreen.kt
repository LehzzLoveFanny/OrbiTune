package app.orbitune.ui.screens.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.orbitune.R
import app.orbitune.core.AppIconManager
import app.orbitune.core.YouTubeClientManager
import app.orbitune.data.model.AppIconVariant
import app.orbitune.data.model.HomeFeed
import app.orbitune.data.model.Track
import app.orbitune.data.model.toTrackOrNull
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.ui.components.OrbiTuneLogoLoader
import app.orbitune.ui.components.SectionHeader
import app.orbitune.ui.components.YTItemCarouselCard
import app.orbitune.ui.components.formatMillis
import app.orbitune.ui.theme.LocalOrbiTuneColors
import app.orbitune.ui.theme.SilverBlueGlow
import coil.compose.AsyncImage
import com.maxrave.kotlinytmusicscraper.YouTube
import com.maxrave.kotlinytmusicscraper.models.AlbumItem
import com.maxrave.kotlinytmusicscraper.models.ArtistItem
import com.maxrave.kotlinytmusicscraper.models.BrowseEndpoint
import com.maxrave.kotlinytmusicscraper.models.PlaylistItem
import com.maxrave.kotlinytmusicscraper.models.SongItem
import com.maxrave.kotlinytmusicscraper.models.VideoItem
import com.maxrave.kotlinytmusicscraper.models.YTItem
import kotlinx.coroutines.launch
import java.util.Calendar

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    ytManager: YouTubeClientManager,
    recentHistory: List<Track>,
    bottomContentPadding: androidx.compose.ui.unit.Dp,
    onPlayTrack: (Track) -> Unit,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onOpenBrowse: (BrowseEndpoint) -> Unit,
    modifier: Modifier = Modifier,
    pausedTrack: Track? = null,
    pausedPositionMs: Long = 0L,
    onResumeSession: (() -> Unit)? = null,
    onLongClickTrack: (Track) -> Unit = {},
    appIconVariant: AppIconVariant = AppIconVariant.DEFAULT,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val greeting = remember(s) {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when (hour) {
            in 5..11 -> s.greetingMorning
            in 12..16 -> s.greetingAfternoon
            in 17..20 -> s.greetingEvening
            else -> s.greetingNight
        }
    }
    var homeFeed by remember { mutableStateOf<HomeFeed?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var showRadioBuilder by remember { mutableStateOf(false) }
    var loadingVibeKey by remember { mutableStateOf<String?>(null) }

    fun reload() {
        scope.launch {
            isLoading = true
            homeFeed = ytManager.loadHomeFeed()
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        if (homeFeed == null) reload()
    }

    fun handleYTItemClick(item: YTItem, shelfItems: List<YTItem>) {
        when (item) {
            is SongItem, is VideoItem -> {
                val tracks = shelfItems.mapNotNull { it.toTrackOrNull() }
                val idx = tracks.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                if (tracks.isNotEmpty()) {
                    onPlayQueue(tracks, idx)
                } else {
                    item.toTrackOrNull()?.let(onPlayTrack)
                }
            }
            is AlbumItem -> onOpenAlbum(item.browseId)
            is ArtistItem -> onOpenArtist(item.id)
            is PlaylistItem -> onOpenPlaylist(item.id)
        }
    }

    if (showRadioBuilder) {
        RadioBuilderSheet(
            ytManager = ytManager,
            recentVideoIds = recentHistory.filterNot { it.isLocal }.map { it.id },
            onDismiss = { showRadioBuilder = false },
            onStartRadioQueue = { tracks -> onPlayQueue(tracks, 0) },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("home_screen"),
        contentPadding = PaddingValues(top = 12.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Top Header Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(appIconVariant.backgroundColorArgb))
                            .border(
                                width = 1.dp,
                                color = if (appIconVariant.isLightBackground) {
                                    Color.Black.copy(alpha = 0.12f)
                                } else {
                                    Color.White.copy(alpha = 0.12f)
                                },
                                shape = RoundedCornerShape(12.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(id = AppIconManager.drawableRes(appIconVariant)),
                            contentDescription = "OrbiTune",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "OrbiTune",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "$greeting • ${s.homeSubtitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                }

                IconButton(
                    onClick = { reload() },
                    modifier = Modifier.size(48.dp).testTag("home_refresh_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = s.homeRefreshCd,
                        tint = colors.textPrimary,
                    )
                }
            }
        }

        // Continue Listening Resume Card
        if (pausedTrack != null && onResumeSession != null) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .border(1.dp, colors.divider, RoundedCornerShape(22.dp))
                        .clip(RoundedCornerShape(22.dp))
                        .combinedClickable(
                            onClick = onResumeSession,
                            onLongClick = { onLongClickTrack(pausedTrack) },
                        )
                        .testTag("home_continue_listening_card"),
                    shape = RoundedCornerShape(22.dp),
                    color = colors.surface,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceElevated),
                        ) {
                            AsyncImage(
                                model = pausedTrack.thumbnailUrl,
                                contentDescription = pausedTrack.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.continueListeningTitle,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent,
                            )
                            Text(
                                text = pausedTrack.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${pausedTrack.artist} • ${formatMillis(pausedPositionMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(colors.accent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = s.play,
                                tint = colors.background,
                            )
                        }
                    }
                }
            }
        }

        // Radio Builder Hero Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(listOf(SilverBlueGlow.copy(alpha = 0.55f), colors.divider)),
                        shape = RoundedCornerShape(24.dp),
                    )
                    .clip(RoundedCornerShape(24.dp))
                    .clickable { showRadioBuilder = true }
                    .testTag("home_radio_builder_card"),
                shape = RoundedCornerShape(24.dp),
                color = colors.accentSoft,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.accent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Radio,
                                contentDescription = null,
                                tint = Color.White,
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = s.radioBuilderTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = s.radioBuilderSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = s.radioBuilderOpenCd,
                        tint = colors.accent,
                    )
                }
            }
        }

        // Quick Vibe / Mood Mix Chips
        item {
            val vibes = remember(s) {
                listOf(
                    Triple("chill", s.vibeChill, Icons.Filled.Spa to "chill lofi indie acoustic hits"),
                    Triple("latenight", s.vibeLateNight, Icons.Filled.NightsStay to "late night r&b slow jams"),
                    Triple("hype", s.vibeHype, Icons.Filled.Bolt to "upbeat pop dance hype hits"),
                    Triple("focus", s.vibeFocus, Icons.Filled.CenterFocusStrong to "deep focus instrumental study beats"),
                    Triple("workout", s.vibeWorkout, Icons.Filled.FitnessCenter to "workout gym energy cardio hits"),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = s.vibeQuickTitle,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(vibes, key = { it.first }) { (key, label, iconAndQuery) ->
                        val (icon, query) = iconAndQuery
                        val busy = loadingVibeKey == key
                        Surface(
                            shape = CircleShape,
                            color = if (busy) colors.accentSoft else colors.surface,
                            modifier = Modifier
                                .border(
                                    width = 1.dp,
                                    color = if (busy) colors.accent else colors.divider,
                                    shape = CircleShape,
                                )
                                .clip(CircleShape)
                                .clickable(enabled = loadingVibeKey == null) {
                                    loadingVibeKey = key
                                    scope.launch {
                                        val res = ytManager.search(query, YouTube.SearchFilter.FILTER_SONG).getOrNull()
                                        val tracks = res?.items.orEmpty().mapNotNull { it.toTrackOrNull() }
                                        loadingVibeKey = null
                                        if (tracks.isNotEmpty()) {
                                            onPlayQueue(tracks.shuffled().take(20), 0)
                                        }
                                    }
                                }
                                .testTag("home_vibe_$key"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (busy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = colors.accent,
                                    )
                                } else {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recently Played Section
        if (recentHistory.isNotEmpty()) {
            item {
                Column {
                    SectionHeader(title = s.recentlyPlayed)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(recentHistory.take(15), key = { "hist_${it.id}" }) { track ->
                            Column(
                                modifier = Modifier
                                    .width(126.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .combinedClickable(
                                        onClick = {
                                            val idx = recentHistory.indexOf(track).coerceAtLeast(0)
                                            onPlayQueue(recentHistory.take(25), idx)
                                        },
                                        onLongClick = { onLongClickTrack(track) },
                                    )
                                    .padding(4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(118.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(colors.surfaceElevated),
                                ) {
                                    AsyncImage(
                                        model = track.thumbnailUrl,
                                        contentDescription = track.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = track.artist,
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
        }

        if (isLoading && homeFeed == null) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().height(260.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    OrbiTuneLogoLoader(size = 72.dp, label = s.homeLoading)
                }
            }
        } else {
            val feed = homeFeed
            if (feed?.error != null && feed.mixedForYou.isEmpty() && feed.charts.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = feed.error,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { reload() },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                        ) {
                            Text(s.retry)
                        }
                    }
                }
            }

            // Mixed for You shelves
            if (feed != null) {
                items(feed.mixedForYou, key = { "shelf_${it.title}" }) { shelf ->
                    Column {
                        SectionHeader(title = shelf.title)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(shelf.items, key = { "${shelf.title}_${it.id}" }) { ytItem ->
                                val trackOrNull = ytItem.toTrackOrNull()
                                YTItemCarouselCard(
                                    item = ytItem,
                                    onClick = { handleYTItemClick(ytItem, shelf.items) },
                                    onLongClick = trackOrNull?.let { t -> { onLongClickTrack(t) } },
                                )
                            }
                        }
                    }
                }

                // SimpMusic Charts
                if (feed.charts.isNotEmpty()) {
                    item {
                        Column {
                            SectionHeader(title = s.chartsTitle)
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(feed.charts, key = { "chart_${it.id}" }) { chart ->
                                    Surface(
                                        modifier = Modifier
                                            .width(188.dp)
                                            .border(1.dp, colors.divider, RoundedCornerShape(20.dp))
                                            .clip(RoundedCornerShape(20.dp))
                                            .clickable { onOpenPlaylist(chart.playlistId) }
                                            .testTag("chart_card_${chart.id}"),
                                        shape = RoundedCornerShape(20.dp),
                                        color = colors.surface,
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Text(
                                                text = chart.country.uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.accent,
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = chart.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.textPrimary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (chart.description.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = chart.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.textSecondary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // New Releases
                if (feed.newReleases.isNotEmpty()) {
                    item {
                        Column {
                            SectionHeader(title = s.newReleasesTitle)
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(feed.newReleases, key = { "rel_${it.id}" }) { album ->
                                    YTItemCarouselCard(
                                        item = album,
                                        onClick = { onOpenAlbum(album.browseId) },
                                    )
                                }
                            }
                        }
                    }
                }

                if (feed.newMusicVideos.isNotEmpty()) {
                    item {
                        Column {
                            SectionHeader(title = s.newMusicVideosTitle)
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(feed.newMusicVideos, key = { "mv_${it.id}" }) { video ->
                                    val trackOrNull = video.toTrackOrNull()
                                    YTItemCarouselCard(
                                        item = video,
                                        onClick = { handleYTItemClick(video, feed.newMusicVideos) },
                                        onLongClick = trackOrNull?.let { t -> { onLongClickTrack(t) } },
                                    )
                                }
                            }
                        }
                    }
                }

                // Mood & Genres
                if (feed.moodCategories.isNotEmpty()) {
                    item {
                        Column {
                            SectionHeader(title = s.moodAndGenresTitle)
                            feed.moodCategories.forEach { cat ->
                                Text(
                                    text = cat.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(cat.items, key = { "mood_${cat.title}_${it.title}" }) { mood ->
                                        Surface(
                                            modifier = Modifier
                                                .border(1.dp, colors.divider, RoundedCornerShape(16.dp))
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable { onOpenBrowse(mood.endpoint) },
                                            shape = RoundedCornerShape(16.dp),
                                            color = colors.surface,
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(end = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(7.dp)
                                                        .height(44.dp)
                                                        .background(Color(mood.stripeColor)),
                                                )
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Text(
                                                    text = mood.title,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = colors.textPrimary,
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
