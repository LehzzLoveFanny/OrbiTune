package app.orbitune.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import app.orbitune.data.model.AudioRouteType
import app.orbitune.data.model.EqualizerState
import app.orbitune.data.model.PlaylistUi
import app.orbitune.data.model.SleepTimerState
import app.orbitune.data.model.Track
import app.orbitune.data.model.highResArtworkUrl
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import app.orbitune.ui.theme.LocalOrbiTuneColors
import coil.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
    queue: List<Track>,
    currentIndex: Int,
    onJumpTo: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onDismiss: () -> Unit,
    smartAutoplayEnabled: Boolean = true,
    onToggleSmartAutoplay: ((Boolean) -> Unit)? = null,
    onVibeMatchQueue: (() -> Unit)? = null,
    onClearPlayedQueue: (() -> Unit)? = null,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .padding(horizontal = 16.dp),
        ) {
            Text(
                text = formatLocalized(s.playbackQueueFmt, queue.size),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            if (onToggleSmartAutoplay != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surfaceElevated,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.smartAutoplayTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                            Text(s.smartAutoplayDesc, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(checked = smartAutoplayEnabled, onCheckedChange = onToggleSmartAutoplay)
                    }
                }
            }
            if (onVibeMatchQueue != null || onClearPlayedQueue != null) {
                val canVibeMatch = (queue.size - (currentIndex + 1)) >= 2
                val canClearPlayed = currentIndex > 0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (onVibeMatchQueue != null) {
                        AssistChip(
                            onClick = onVibeMatchQueue,
                            enabled = canVibeMatch,
                            leadingIcon = {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(s.queueVibeMatch, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = colors.surfaceElevated,
                                labelColor = colors.textPrimary,
                                leadingIconContentColor = colors.accent,
                            ),
                            modifier = Modifier.testTag("queue_vibe_match_chip"),
                        )
                    }
                    if (onClearPlayedQueue != null) {
                        AssistChip(
                            onClick = onClearPlayedQueue,
                            enabled = canClearPlayed,
                            leadingIcon = {
                                Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(s.queueClearPlayed, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = colors.surfaceElevated,
                                labelColor = colors.textPrimary,
                                leadingIconContentColor = colors.accent,
                            ),
                            modifier = Modifier.testTag("queue_clear_played_chip"),
                        )
                    }
                }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(queue, key = { idx, t -> "q_${idx}_${t.id}" }) { idx, track ->
                    val isCurrent = idx == currentIndex
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onJumpTo(idx) },
                        color = if (isCurrent) colors.accentSoft else colors.surfaceElevated,
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(
                                model = highResArtworkUrl(track.thumbnailUrl, size = 180),
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isCurrent) colors.accent else colors.textPrimary,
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
                            if (idx > 0) {
                                IconButton(onClick = { onMoveItem(idx, idx - 1) }, modifier = Modifier.size(38.dp)) {
                                    Icon(Icons.Filled.ArrowUpward, contentDescription = s.moveUp, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (idx < queue.lastIndex) {
                                IconButton(onClick = { onMoveItem(idx, idx + 1) }, modifier = Modifier.size(38.dp)) {
                                    Icon(Icons.Filled.ArrowDownward, contentDescription = s.moveDown, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                            IconButton(onClick = { onRemoveItem(idx) }, modifier = Modifier.size(38.dp)) {
                                Icon(Icons.Filled.Close, contentDescription = s.removeFromQueueCd, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerBottomSheet(
    eqState: EqualizerState,
    onToggleEnabled: (Boolean) -> Unit,
    onSetBandLevel: (Short, Short) -> Unit,
    onApplyPreset: (Int) -> Unit,
    onSetBassBoost: (Int) -> Unit,
    onSetTrebleBoost: (Int) -> Unit,
    onResetFlat: () -> Unit,
    onDismiss: () -> Unit,
    currentAudioRoute: AudioRouteType = AudioRouteType.SPEAKER,
    autoEqProfileEnabled: Boolean = true,
    onToggleAutoEqProfile: ((Boolean) -> Unit)? = null,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val routeIcon = when (currentAudioRoute) {
        AudioRouteType.BLUETOOTH -> Icons.Filled.Bluetooth
        AudioRouteType.WIRED -> Icons.Filled.Headphones
        AudioRouteType.SPEAKER -> Icons.Filled.Speaker
    }
    val routeLabel = when (currentAudioRoute) {
        AudioRouteType.BLUETOOTH -> "Bluetooth"
        AudioRouteType.WIRED -> "Headset Kabel"
        AudioRouteType.SPEAKER -> "Speaker"
    }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("equalizer_sheet"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(s.equalizerTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(2.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.accentSoft,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(routeIcon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(14.dp))
                            Text(
                                text = routeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.accent,
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onResetFlat) { Text(s.eqReset, color = colors.accent) }
                    Switch(checked = eqState.enabled, onCheckedChange = onToggleEnabled)
                }
            }
            if (onToggleAutoEqProfile != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surfaceElevated,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.autoEqProfileTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                            Text(s.autoEqProfileDesc, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(checked = autoEqProfileEnabled, onCheckedChange = onToggleAutoEqProfile)
                    }
                }
            }

            if (!eqState.isAvailable) {
                Text(
                    text = s.eqNeedSongMsg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(vertical = 20.dp),
                )
            } else {
                if (eqState.presets.isNotEmpty()) {
                    Text(s.eqPreset, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        eqState.presets.forEachIndexed { idx, name ->
                            FilterChip(
                                selected = eqState.currentPresetIndex == idx,
                                onClick = { onApplyPreset(idx) },
                                label = { Text(name) },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                Text(formatLocalized(s.eqBassBoostFmt, eqState.bassBoostStrength / 10), style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                Slider(
                    value = eqState.bassBoostStrength.toFloat(),
                    onValueChange = { onSetBassBoost(it.toInt()) },
                    valueRange = 0f..1000f,
                    colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent),
                )

                val minRange = eqState.bands.firstOrNull()?.minLevelMb?.toFloat() ?: -1500f
                val maxRange = eqState.bands.firstOrNull()?.maxLevelMb?.toFloat() ?: 1500f
                Text(formatLocalized(s.eqTrebleFmt, eqState.trebleBoostMb / 100), style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                Slider(
                    value = eqState.trebleBoostMb.toFloat().coerceIn(minRange, maxRange),
                    onValueChange = { onSetTrebleBoost(it.toInt()) },
                    valueRange = minRange..maxRange,
                    colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent),
                )

                Spacer(modifier = Modifier.height(8.dp))
                Text(s.eqFreqBands, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                eqState.bands.forEach { band ->
                    val freqText = if (band.centerFreqHz >= 1000) {
                        "${band.centerFreqHz / 1000} kHz"
                    } else {
                        "${band.centerFreqHz} Hz"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(freqText, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary, modifier = Modifier.width(64.dp))
                        Slider(
                            value = band.levelMb.toFloat(),
                            onValueChange = { onSetBandLevel(band.index, it.toInt().toShort()) },
                            valueRange = band.minLevelMb.toFloat()..band.maxLevelMb.toFloat(),
                            colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${band.levelMb / 100} dB",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textPrimary,
                            modifier = Modifier.width(46.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerBottomSheet(
    state: SleepTimerState,
    onStartTimer: (minutes: Int, finishCurrentSong: Boolean) -> Unit,
    onCancelTimer: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    var finishSong by remember(state.finishCurrentSong) { mutableStateOf(state.finishCurrentSong) }
    val presets = listOf(10, 15, 30, 45, 60, 90)

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .testTag("sleep_timer_sheet"),
        ) {
            Text(s.sleepTimerTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.textPrimary)
            if (state.isActive) {
                Spacer(modifier = Modifier.height(6.dp))
                val label = if (state.remainingMillis > 0L) {
                    formatLocalized(s.sleepStopsInFmt, formatMillis(state.remainingMillis))
                } else {
                    s.sleepStopsAfterSong
                }
                Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.accent)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    s.sleepFinishCurrentSong,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                Switch(checked = finishSong, onCheckedChange = { finishSong = it })
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { mins ->
                    OutlinedButton(
                        onClick = {
                            onStartTimer(mins, finishSong)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(formatLocalized(s.minutesShortFmt, mins))
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        onStartTimer(0, true)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(s.sleepEndOfSong)
                }
                if (state.isActive) {
                    OutlinedButton(
                        onClick = {
                            onCancelTimer()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(s.sleepTurnOff)
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
fun AddToPlaylistDialog(
    track: Track,
    playlists: List<PlaylistUi>,
    onSelectPlaylist: (Long) -> Unit,
    onCreateNewPlaylist: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    var newName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text(s.addToPlaylistTitle, color = colors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(track.title, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                playlists.forEach { pl ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceElevated)
                            .clickable {
                                onSelectPlaylist(pl.id)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = colors.accent)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("${pl.name} (${pl.trackCount})", color = colors.textPrimary)
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text(s.addToPlaylistPlaceholder) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            if (newName.isNotBlank()) {
                Button(
                    onClick = {
                        onCreateNewPlaylist(newName.trim())
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(s.createAndSave)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.close) }
        },
    )
}

@Composable
fun PlaylistNameDialog(
    title: String,
    initialValue: String = "",
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    var text by remember(initialValue) { mutableStateOf(initialValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text(title, color = colors.textPrimary) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(s.playlistNamePlaceholder) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (text.isNotBlank()) {
                        onConfirm(text.trim())
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        },
    )
}
