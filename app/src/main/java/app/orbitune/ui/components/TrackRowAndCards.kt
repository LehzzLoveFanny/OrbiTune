package app.orbitune.ui.components

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QueuePlayNext
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.orbitune.data.model.DownloadTaskState
import app.orbitune.data.model.Track
import app.orbitune.i18n.AppStrings
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import app.orbitune.ui.theme.LocalOrbiTuneColors
import coil.compose.AsyncImage
import com.maxrave.kotlinytmusicscraper.models.AlbumItem
import com.maxrave.kotlinytmusicscraper.models.ArtistItem
import com.maxrave.kotlinytmusicscraper.models.PlaylistItem
import com.maxrave.kotlinytmusicscraper.models.SongItem
import com.maxrave.kotlinytmusicscraper.models.VideoItem
import com.maxrave.kotlinytmusicscraper.models.YTItem
import java.util.Locale
import kotlin.math.roundToInt

fun formatDuration(seconds: Int): String {
    if (seconds <= 0) return "--:--"
    val mins = seconds / 60
    val secs = seconds % 60
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

fun formatMillis(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

fun shareTrack(context: Context, track: Track, strings: AppStrings) {
    val text = if (track.isLocal) {
        "${track.title} — ${track.artist}"
    } else {
        formatLocalized(strings.shareMessageFmt, track.title, track.artist, track.shareLink)
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, track.title)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, strings.shareSongChooser))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackListRow(
    track: Track,
    isCurrent: Boolean = false,
    isDownloaded: Boolean = false,
    downloadTask: DownloadTaskState? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    onDeleteDownload: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onOpenArtist: ((String) -> Unit)? = null,
    onOpenAlbum: ((String) -> Unit)? = null,
    extraActions: (@Composable (() -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }
    var swipeOffsetX by remember { mutableFloatStateOf(0f) }
    val animatedOffsetX by animateFloatAsState(
        targetValue = swipeOffsetX.coerceIn(-130f, 130f),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "track_swipe_x",
    )
    val swipeEnabled = onPlayNext != null || onAddToQueue != null

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp)),
    ) {
        if (swipeEnabled && kotlin.math.abs(animatedOffsetX) > 4f) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .background(colors.accentSoft)
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (animatedOffsetX > 8f && onPlayNext != null) {
                        Icon(
                            imageVector = Icons.Filled.QueuePlayNext,
                            contentDescription = s.playNext,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = s.playNext,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (animatedOffsetX < -8f && onAddToQueue != null) {
                        Text(
                            text = s.addToQueue,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = s.addToQueue,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(animatedOffsetX.roundToInt(), 0) }
                .clip(RoundedCornerShape(18.dp))
                .then(
                    if (swipeEnabled) {
                        Modifier.pointerInput(track.id, onPlayNext, onAddToQueue) {
                            detectHorizontalDragGestures(
                                onDragStart = { swipeOffsetX = 0f },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    val next = swipeOffsetX + dragAmount
                                    swipeOffsetX = when {
                                        next > 0f && onPlayNext == null -> 0f
                                        next < 0f && onAddToQueue == null -> 0f
                                        else -> next.coerceIn(-140f, 140f)
                                    }
                                },
                                onDragEnd = {
                                    if (swipeOffsetX > 76f && onPlayNext != null) {
                                        onPlayNext()
                                        Toast.makeText(context, s.addedToPlayNextToast, Toast.LENGTH_SHORT).show()
                                    } else if (swipeOffsetX < -76f && onAddToQueue != null) {
                                        onAddToQueue()
                                        Toast.makeText(context, s.addedToQueueToast, Toast.LENGTH_SHORT).show()
                                    }
                                    swipeOffsetX = 0f
                                },
                                onDragCancel = { swipeOffsetX = 0f },
                            )
                        }
                    } else {
                        Modifier
                    },
                )
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                )
                .testTag("track_row_${track.id}"),
            shape = RoundedCornerShape(18.dp),
            color = if (isCurrent) colors.accentSoft else colors.surface.copy(alpha = 0f),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                if (track.thumbnailUrl.isNotBlank()) {
                    AsyncImage(
                        model = track.thumbnailUrl,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.MusicNote,
                        contentDescription = null,
                        tint = colors.accent,
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (isCurrent) colors.accent else colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isDownloaded) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = s.savedOfflineCd,
                            tint = colors.accent,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = buildString {
                            append(track.artist)
                            if (track.durationSec > 0) {
                                append(" • ")
                                append(formatDuration(track.durationSec))
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (downloadTask != null) {
                if (downloadTask.progress >= 0f) {
                    CircularProgressIndicator(
                        progress = { downloadTask.progress },
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.2.dp,
                        color = colors.accent,
                    )
                } else {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.2.dp,
                        color = colors.accent,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("track_menu_${track.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = s.trackOptionsCd,
                        tint = colors.textSecondary,
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    if (onPlayNext != null) {
                        DropdownMenuItem(
                            text = { Text(s.playNext) },
                            leadingIcon = { Icon(Icons.Filled.QueuePlayNext, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onPlayNext()
                            },
                        )
                    }
                    if (onAddToQueue != null) {
                        DropdownMenuItem(
                            text = { Text(s.addToQueue) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onAddToQueue()
                            },
                        )
                    }
                    if (!track.isLocal) {
                        if (isDownloaded && onDeleteDownload != null) {
                            DropdownMenuItem(
                                text = { Text(s.deleteDownload) },
                                leadingIcon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onDeleteDownload()
                                },
                            )
                        } else if (!isDownloaded && onDownload != null) {
                            DropdownMenuItem(
                                text = { Text(s.download) },
                                leadingIcon = { Icon(Icons.Filled.Download, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onDownload()
                                },
                            )
                        }
                    }
                    if (onAddToPlaylist != null) {
                        DropdownMenuItem(
                            text = { Text(s.addToPlaylist) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onAddToPlaylist()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(s.share) },
                        leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            shareTrack(context, track, s)
                        },
                    )
                    if (!track.artistId.isNullOrBlank() && onOpenArtist != null) {
                        DropdownMenuItem(
                            text = { Text(s.viewArtist) },
                            leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onOpenArtist(track.artistId)
                            },
                        )
                    }
                    if (!track.albumId.isNullOrBlank() && onOpenAlbum != null) {
                        DropdownMenuItem(
                            text = { Text(s.viewAlbum) },
                            leadingIcon = { Icon(Icons.Filled.Album, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onOpenAlbum(track.albumId)
                            },
                        )
                    }
                    extraActions?.invoke { menuExpanded = false }
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun YTItemCarouselCard(
    item: YTItem,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val isArtist = item is ArtistItem
    val subtitle = when (item) {
        is SongItem -> item.artists.joinToString(", ") { it.name }.ifBlank { s.songNoun }
        is VideoItem -> item.artists.joinToString(", ") { it.name }.ifBlank { s.musicVideoNoun }
        is AlbumItem -> item.artists?.joinToString(", ") { it.name }?.ifBlank { s.albumNoun } ?: s.albumNoun
        is PlaylistItem -> item.author?.name ?: item.songCountText ?: s.playlistNoun
        is ArtistItem -> item.subscribers ?: s.artistNoun
    }

    Column(
        modifier = modifier
            .width(146.dp)
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(4.dp)
            .testTag("yt_card_${item.id}"),
    ) {
        Box(
            modifier = Modifier
                .size(138.dp)
                .clip(if (isArtist) CircleShape else RoundedCornerShape(18.dp))
                .background(colors.surfaceElevated)
                .border(
                    width = 0.8.dp,
                    color = colors.divider,
                    shape = if (isArtist) CircleShape else RoundedCornerShape(18.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = item.thumbnail,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall,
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

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = colors.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}
