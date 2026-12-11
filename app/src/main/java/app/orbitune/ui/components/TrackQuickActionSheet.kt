package app.orbitune.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QueuePlayNext
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.orbitune.data.model.PlaylistUi
import app.orbitune.data.model.Track
import app.orbitune.data.model.TrackTagOverride
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import app.orbitune.ui.theme.LocalOrbiTuneColors
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackQuickActionSheet(
    track: Track,
    isFavorite: Boolean,
    isDownloaded: Boolean,
    playlists: List<PlaylistUi>,
    hasTagOverride: Boolean,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleFavorite: () -> Unit,
    onStartSongRadio: () -> Unit,
    onShareSongCard: () -> Unit,
    onShareLink: () -> Unit,
    onDownload: () -> Unit,
    onDeleteDownload: () -> Unit,
    onAddToPlaylist: (Long) -> Unit,
    onCreateAndAddPlaylist: (String) -> Unit,
    onEditTrackInfo: () -> Unit,
    onViewArtist: (() -> Unit)? = null,
    onViewAlbum: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val context = LocalContext.current
    var newPlaylistName by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .heightIn(max = 650.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 20.dp)
                .testTag("track_quick_action_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Track Header
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colors.surfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(20.dp)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.background),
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
                            Icon(Icons.Filled.MusicNote, contentDescription = null, tint = colors.accent)
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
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
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(48.dp).testTag("quick_action_favorite"),
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = if (isFavorite) s.removeFromFavoritesCd else s.likeSongCd,
                            tint = if (isFavorite) Color(0xFFFF4D6D) else colors.textSecondary,
                        )
                    }
                }
            }

            // Fast Queue / Radio / Share Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QuickActionPill(
                    icon = Icons.Filled.QueuePlayNext,
                    label = s.playNext,
                    testTag = "quick_action_play_next",
                    onClick = {
                        onPlayNext()
                        Toast.makeText(context, s.addedToPlayNextToast, Toast.LENGTH_SHORT).show()
                        onDismiss()
                    },
                )
                QuickActionPill(
                    icon = Icons.AutoMirrored.Filled.QueueMusic,
                    label = s.addToQueue,
                    testTag = "quick_action_add_queue",
                    onClick = {
                        onAddToQueue()
                        Toast.makeText(context, s.addedToQueueToast, Toast.LENGTH_SHORT).show()
                        onDismiss()
                    },
                )
                QuickActionPill(
                    icon = Icons.Filled.Radio,
                    label = s.songRadioAction,
                    testTag = "quick_action_song_radio",
                    onClick = {
                        onStartSongRadio()
                        onDismiss()
                    },
                )
                QuickActionPill(
                    icon = Icons.Filled.Smartphone,
                    label = s.shareSongCard,
                    testTag = "quick_action_share_card",
                    onClick = {
                        onDismiss()
                        onShareSongCard()
                    },
                )
            }

            // Inline Playlist Picker + Inline Creator
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colors.surfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(20.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = s.longPressPlaylistsTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )

                    if (playlists.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            playlists.forEach { pl ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = colors.accentSoft,
                                    modifier = Modifier
                                        .border(1.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            onAddToPlaylist(pl.id)
                                            onDismiss()
                                        }
                                        .testTag("quick_add_playlist_${pl.id}"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.QueueMusic,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "${pl.name} (${pl.trackCount})",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = newPlaylistName,
                            onValueChange = { newPlaylistName = it },
                            placeholder = { Text(s.quickNewPlaylistHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_new_playlist_input"),
                        )
                        Button(
                            onClick = {
                                val trimmed = newPlaylistName.trim()
                                if (trimmed.isNotEmpty()) {
                                    onCreateAndAddPlaylist(trimmed)
                                    newPlaylistName = ""
                                    onDismiss()
                                }
                            },
                            enabled = newPlaylistName.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                            modifier = Modifier.testTag("quick_create_playlist_btn"),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = s.createAndSave, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Secondary Actions List
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colors.surfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(20.dp)),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (!track.isLocal) {
                        QuickActionRow(
                            icon = if (isDownloaded) Icons.Filled.DeleteOutline else Icons.Filled.Download,
                            title = if (isDownloaded) s.deleteDownload else s.download,
                            onClick = {
                                if (isDownloaded) onDeleteDownload() else onDownload()
                                onDismiss()
                            },
                        )
                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 52.dp))
                    }
                    QuickActionRow(
                        icon = Icons.Filled.Edit,
                        title = s.editTrackInfoTitle + if (hasTagOverride) " *" else "",
                        onClick = {
                            onDismiss()
                            onEditTrackInfo()
                        },
                    )
                    HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 52.dp))
                    QuickActionRow(
                        icon = Icons.Filled.Share,
                        title = s.shareSongLink,
                        onClick = {
                            onShareLink()
                            onDismiss()
                        },
                    )
                    if (onViewArtist != null) {
                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 52.dp))
                        QuickActionRow(
                            icon = Icons.Filled.Person,
                            title = s.viewArtist,
                            onClick = {
                                onDismiss()
                                onViewArtist()
                            },
                        )
                    }
                    if (onViewAlbum != null) {
                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 52.dp))
                        QuickActionRow(
                            icon = Icons.Filled.Album,
                            title = s.viewAlbum,
                            onClick = {
                                onDismiss()
                                onViewAlbum()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    Surface(
        shape = CircleShape,
        color = colors.surfaceElevated,
        modifier = Modifier
            .border(1.dp, colors.divider, CircleShape)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
            )
        }
    }
}

@Composable
private fun QuickActionRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary,
        )
    }
}

@Composable
fun EditTrackTagDialog(
    track: Track,
    existingOverride: TrackTagOverride?,
    onSave: (title: String?, artist: String?, album: String?, customCoverUri: String?) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var title by remember(track.id, existingOverride) {
        mutableStateOf(existingOverride?.customTitle ?: track.title)
    }
    var artist by remember(track.id, existingOverride) {
        mutableStateOf(existingOverride?.customArtist ?: track.artist)
    }
    var album by remember(track.id, existingOverride) {
        mutableStateOf(existingOverride?.customAlbum ?: track.album.orEmpty())
    }
    var customCoverUri by remember(track.id, existingOverride) {
        mutableStateOf(existingOverride?.customArtworkUri)
    }
    var isSavingCover by remember { mutableStateOf(false) }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { pickedUri ->
        if (pickedUri == null) return@rememberLauncherForActivityResult
        isSavingCover = true
        scope.launch {
            val savedPath = persistCustomTrackCover(context, track.id, pickedUri)
            isSavingCover = false
            if (savedPath != null) {
                customCoverUri = savedPath
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text(s.editTrackInfoTitle, fontWeight = FontWeight.Bold, color = colors.textPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surfaceElevated)
                            .border(1.dp, colors.divider, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        val previewModel = customCoverUri?.takeIf { it.isNotBlank() } ?: track.thumbnailUrl
                        if (previewModel.isNotBlank()) {
                            AsyncImage(
                                model = previewModel,
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize(),
                            )
                        } else {
                            Icon(Icons.Filled.MusicNote, contentDescription = null, tint = colors.accent)
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                coverPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            enabled = !isSavingCover,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.editTrackPickCover)
                        }
                        if (existingOverride != null || !customCoverUri.isNullOrBlank()) {
                            TextButton(
                                onClick = {
                                    customCoverUri = null
                                    onReset()
                                    onDismiss()
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            ) {
                                Text(s.editTrackResetCover, color = colors.textSecondary)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(s.editTrackTitleLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_track_title_input"),
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text(s.editTrackArtistLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_track_artist_input"),
                )
                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it },
                    label = { Text(s.editTrackAlbumLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_track_album_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        title.trim().takeIf { it.isNotBlank() && it != track.title },
                        artist.trim().takeIf { it.isNotBlank() && it != track.artist },
                        album.trim().takeIf { it.isNotBlank() && it != track.album.orEmpty() },
                        customCoverUri,
                    )
                    Toast.makeText(context, s.editTrackSavedToast, Toast.LENGTH_SHORT).show()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                modifier = Modifier.testTag("edit_track_save_button"),
            ) {
                Text(s.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        },
    )
}

private suspend fun persistCustomTrackCover(
    context: Context,
    trackId: String,
    sourceUri: Uri,
): String? = withContext(Dispatchers.IO) {
    runCatching {
        val dir = File(context.filesDir, "custom_covers").apply { mkdirs() }
        val safeId = trackId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(48)
        val outFile = File(dir, "${safeId}_${System.currentTimeMillis()}.jpg")
        val raw = context.contentResolver.openInputStream(sourceUri)?.use { BitmapFactory.decodeStream(it) }
            ?: return@withContext null
        val maxSide = 720
        val scale = minOf(maxSide.toFloat() / raw.width.coerceAtLeast(1), maxSide.toFloat() / raw.height.coerceAtLeast(1), 1f)
        val finalBmp = if (scale < 0.99f) {
            Bitmap.createScaledBitmap(
                raw,
                (raw.width * scale).toInt().coerceAtLeast(1),
                (raw.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            raw
        }
        FileOutputStream(outFile).use { fos ->
            finalBmp.compress(Bitmap.CompressFormat.JPEG, 88, fos)
        }
        if (finalBmp !== raw) finalBmp.recycle()
        raw.recycle()
        Uri.fromFile(outFile).toString()
    }.getOrNull()
}
