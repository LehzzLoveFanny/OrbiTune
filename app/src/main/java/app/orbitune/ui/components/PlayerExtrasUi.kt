package app.orbitune.ui.components

import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as ComposeRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.SpatialAudioOff
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.filled.Album
import app.orbitune.data.model.AmbientSoundscapeState
import app.orbitune.data.model.AudioPlaybackConfig
import app.orbitune.data.model.LyricsState
import app.orbitune.data.model.PlaybackEffectPreset
import app.orbitune.data.model.SongMoment
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import app.orbitune.playback.PlayerUiState
import app.orbitune.ui.theme.LocalOrbiTuneColors
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioEffectsBottomSheet(
    playerState: PlayerUiState,
    audioConfig: AudioPlaybackConfig,
    onApplyPreset: (PlaybackEffectPreset) -> Unit,
    onSetSpeedAndPitch: (Float, Float) -> Unit,
    onSetReverbEnabled: (Boolean) -> Unit,
    onSetSpatial8dEnabled: (Boolean) -> Unit,
    onSetSmartAutoplayEnabled: (Boolean) -> Unit,
    onToggleAbLoop: () -> Unit,
    onClearAbLoop: () -> Unit,
    onDismiss: () -> Unit,
    onSetVocalReducerEnabled: (Boolean) -> Unit = {},
    onSetSkipSilenceEnabled: (Boolean) -> Unit = {},
    onSetLoudnessLimiterEnabled: (Boolean) -> Unit = {},
    onOpenAmbientMixer: (() -> Unit)? = null,
    onOpenBpmMetronome: (() -> Unit)? = null,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("audio_effects_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Speed, contentDescription = null, tint = colors.accent)
                    Text(
                        text = s.audioEffectsTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                }
                TextButton(onClick = { onApplyPreset(PlaybackEffectPreset.NORMAL) }) {
                    Text(s.eqReset, color = colors.accent)
                }
            }

            // Preset Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    PlaybackEffectPreset.NORMAL,
                    PlaybackEffectPreset.SLOWED_REVERB,
                    PlaybackEffectPreset.NIGHTCORE,
                    PlaybackEffectPreset.SPATIAL_8D,
                ).forEach { preset ->
                    val selected = audioConfig.effectPreset == preset
                    FilterChip(
                        selected = selected,
                        onClick = { onApplyPreset(preset) },
                        label = { Text(s.effectPresetLabel(preset)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.accentSoft,
                            selectedLabelColor = colors.accent,
                        ),
                        modifier = Modifier.testTag("effect_preset_${preset.name.lowercase()}"),
                    )
                }
            }

            // Speed & Pitch Sliders
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colors.surfaceElevated,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(s.playbackSpeedLabel, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                        Text(
                            String.format(Locale.US, "%.2fx", audioConfig.playbackSpeed),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                        )
                    }
                    Slider(
                        value = audioConfig.playbackSpeed.coerceIn(0.5f, 2.0f),
                        onValueChange = { raw ->
                            val snapped = (raw * 20f).roundToInt() / 20f
                            onSetSpeedAndPitch(snapped, audioConfig.playbackPitch)
                        },
                        valueRange = 0.5f..2.0f,
                        colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(s.playbackPitchLabel, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                        Text(
                            String.format(Locale.US, "%.2fx", audioConfig.playbackPitch),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                        )
                    }
                    Slider(
                        value = audioConfig.playbackPitch.coerceIn(0.5f, 2.0f),
                        onValueChange = { raw ->
                            val snapped = (raw * 20f).roundToInt() / 20f
                            onSetSpeedAndPitch(audioConfig.playbackSpeed, snapped)
                        },
                        valueRange = 0.5f..2.0f,
                        colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent),
                    )
                }
            }

            // Reverb, 8D Spatial & Smart Autoplay Radio toggles
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colors.surfaceElevated,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = Color(0xFFBF5AF2), modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.reverbEffectTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                            Text(s.reverbEffectDesc, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                        Switch(checked = audioConfig.reverbEnabled, onCheckedChange = onSetReverbEnabled)
                    }
                    HorizontalDivider(color = colors.divider)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.SpatialAudioOff, contentDescription = null, tint = Color(0xFF5A9DF8), modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.spatial8dTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                            Text(s.spatial8dDesc, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                        Switch(checked = audioConfig.spatial8dEnabled, onCheckedChange = onSetSpatial8dEnabled)
                    }
                    HorizontalDivider(color = colors.divider)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Radio, contentDescription = null, tint = Color(0xFF34C759), modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.smartAutoplayTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                            Text(s.smartAutoplayDesc, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                        Switch(checked = audioConfig.smartAutoplayEnabled, onCheckedChange = onSetSmartAutoplayEnabled)
                    }
                    HorizontalDivider(color = colors.divider)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Mic, contentDescription = null, tint = Color(0xFFFF6482), modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.karaokeModeTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                            Text(s.karaokeModeDesc, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                        Switch(
                            checked = audioConfig.vocalReducerEnabled,
                            onCheckedChange = onSetVocalReducerEnabled,
                            modifier = Modifier.testTag("karaoke_vocal_cut_switch"),
                        )
                    }
                    HorizontalDivider(color = colors.divider)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.FastForward, contentDescription = null, tint = Color(0xFF0A84FF), modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.skipSilenceTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                            Text(s.skipSilenceDesc, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                        Switch(
                            checked = audioConfig.skipSilenceEnabled,
                            onCheckedChange = onSetSkipSilenceEnabled,
                            modifier = Modifier.testTag("skip_silence_switch"),
                        )
                    }
                    HorizontalDivider(color = colors.divider)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.VolumeUp, contentDescription = null, tint = Color(0xFFFF9F0A), modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.loudnessLimiterTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                            Text(s.loudnessLimiterDesc, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                        Switch(
                            checked = audioConfig.loudnessLimiterEnabled,
                            onCheckedChange = onSetLoudnessLimiterEnabled,
                            modifier = Modifier.testTag("loudness_limiter_switch"),
                        )
                    }
                }
            }

            // A-B Loop Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colors.surfaceElevated,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Repeat, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                        Text(s.abLoopTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    }
                    val abStatusText = when {
                        playerState.abLoopStartMs != null && playerState.abLoopEndMs != null ->
                            formatLocalized(
                                s.abLoopActiveRangeFmt,
                                formatMillis(playerState.abLoopStartMs),
                                formatMillis(playerState.abLoopEndMs),
                            )
                        playerState.abLoopStartMs != null ->
                            formatLocalized(s.abLoopPointASetFmt, formatMillis(playerState.abLoopStartMs))
                        else -> s.abLoopHint
                    }
                    Text(abStatusText, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        val actionLabel = when {
                            playerState.abLoopStartMs == null -> s.abLoopSetA
                            playerState.abLoopEndMs == null -> s.abLoopSetB
                            else -> s.abLoopClear
                        }
                        Button(
                            onClick = onToggleAbLoop,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                            modifier = Modifier.weight(1f).testTag("ab_loop_toggle_button"),
                        ) {
                            Text(actionLabel)
                        }
                        if (playerState.abLoopStartMs != null) {
                            OutlinedButton(
                                onClick = onClearAbLoop,
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(s.abLoopClear)
                            }
                        }
                    }
                }
            }

            if (onOpenAmbientMixer != null) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenAmbientMixer()
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audio_effects_open_ambient_button"),
                ) {
                    Icon(Icons.Filled.Spa, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(s.ambientMixerTitle)
                }
            }

            if (onOpenBpmMetronome != null) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenBpmMetronome()
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audio_effects_open_bpm_button"),
                ) {
                    Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(s.bpmMetronomeTitle)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AmbientMixerBottomSheet(
    state: AmbientSoundscapeState,
    onUpdate: (AmbientSoundscapeState) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("ambient_mixer_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Filled.Spa, contentDescription = null, tint = colors.accent)
                    Column {
                        Text(
                            text = s.ambientMixerTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = s.ambientMixerSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                }
                Switch(
                    checked = state.enabled,
                    onCheckedChange = { onUpdate(state.copy(enabled = it)) },
                    modifier = Modifier.testTag("ambient_mixer_master_switch"),
                )
            }

            AmbientChannelSliderCard(
                icon = Icons.Filled.WaterDrop,
                iconTint = Color(0xFF64D2FF),
                label = s.ambientRain,
                value = state.rainLevel,
                onValueChange = { v -> onUpdate(state.copy(enabled = true, rainLevel = v)) },
            )
            AmbientChannelSliderCard(
                icon = Icons.Filled.Waves,
                iconTint = Color(0xFF5A9DF8),
                label = s.ambientOcean,
                value = state.wavesLevel,
                onValueChange = { v -> onUpdate(state.copy(enabled = true, wavesLevel = v)) },
            )
            AmbientChannelSliderCard(
                icon = Icons.Filled.Album,
                iconTint = Color(0xFFFF9F0A),
                label = s.ambientVinyl,
                value = state.vinylLevel,
                onValueChange = { v -> onUpdate(state.copy(enabled = true, vinylLevel = v)) },
            )
            AmbientChannelSliderCard(
                icon = Icons.Filled.LocalCafe,
                iconTint = Color(0xFF34C759),
                label = s.ambientCafe,
                value = state.cafeLevel,
                onValueChange = { v -> onUpdate(state.copy(enabled = true, cafeLevel = v)) },
            )

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun AmbientChannelSliderCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceElevated,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
                    Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                }
                Text(
                    text = "${(value * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.accent,
                )
            }
            Slider(
                value = value.coerceIn(0f, 1f),
                onValueChange = onValueChange,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent),
            )
        }
    }
}

@Composable
fun DrivingModeOverlay(
    playerState: PlayerUiState,
    lyricsState: LyricsState,
    isFavorite: Boolean,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleAbLoop: () -> Unit,
    onClose: () -> Unit,
) {
    val s = LocalAppStrings.current
    val track = playerState.currentTrack
    val view = LocalView.current

    BackHandler(onBack = onClose)

    // Keep screen awake while Driving Mode is active
    DisposableEffect(view) {
        val prev = view.keepScreenOn
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = prev
        }
    }

    var gestureFeedback by remember { mutableStateOf<String?>(null) }
    var dragAccumulatedX by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(gestureFeedback) {
        if (gestureFeedback != null) {
            delay(1300L)
            gestureFeedback = null
        }
    }

    val activeLyric = lyricsState.lines.getOrNull(lyricsState.activeLineIndex)
        ?.takeIf { !it.isInstrumental && it.text.isNotBlank() }
        ?.text

    val c1 = playerState.gradientColors.getOrElse(0) { Color(0xFF15253B) }
    val c3 = playerState.gradientColors.getOrElse(2) { Color(0xFF06090F) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(c1, c3, Color(0xFF040508))))
            .windowInsetsPadding(WindowInsets.systemBars)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        onTogglePlayPause()
                        gestureFeedback = if (playerState.isPlaying) s.pause else s.play
                    },
                )
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccumulatedX = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        dragAccumulatedX += dragAmount
                    },
                    onDragEnd = {
                        if (dragAccumulatedX < -95f) {
                            onSkipNext()
                            gestureFeedback = s.next
                        } else if (dragAccumulatedX > 95f) {
                            onSkipPrevious()
                            gestureFeedback = s.previous
                        }
                        dragAccumulatedX = 0f
                    },
                    onDragCancel = { dragAccumulatedX = 0f },
                )
            }
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .testTag("driving_mode_screen"),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Text(
                            text = s.drivingModeTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .testTag("driving_mode_close"),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = s.close, tint = Color.White, modifier = Modifier.size(28.dp))
                }
            }

            // Cover & High-Contrast Info
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(164.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(1.5.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(28.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!track?.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = track!!.thumbnailUrl,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(Icons.Filled.MusicNote, contentDescription = null, tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(64.dp))
                    }
                }

                Text(
                    text = track?.title ?: s.appInfoTitle,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track?.artist ?: "",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (!activeLyric.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.11f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = activeLyric,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }

                Text(
                    text = s.drivingModeGestureHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.62f),
                    textAlign = TextAlign.Center,
                )
            }

            // Huge Ergonomic Controls
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable(onClick = onSkipPrevious)
                            .testTag("driving_prev"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.FastRewind, contentDescription = s.previous, tint = Color.White, modifier = Modifier.size(40.dp))
                    }

                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable(onClick = onTogglePlayPause)
                            .testTag("driving_play_pause"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (playerState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (playerState.isPlaying) s.pause else s.play,
                            tint = Color(0xFF0A0D14),
                            modifier = Modifier.size(54.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable(onClick = onSkipNext)
                            .testTag("driving_next"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.FastForward, contentDescription = s.next, tint = Color.White, modifier = Modifier.size(40.dp))
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isFavorite) Color(0x33FF4D6D) else Color.White.copy(alpha = 0.12f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onToggleFavorite),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = s.likeSongCd,
                                tint = if (isFavorite) Color(0xFFFF4D6D) else Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(s.notifFavorite, color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    val hasAb = playerState.abLoopStartMs != null
                    Surface(
                        shape = CircleShape,
                        color = if (hasAb) Color(0x445A9DF8) else Color.White.copy(alpha = 0.12f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onToggleAbLoop),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Filled.Repeat, contentDescription = s.abLoopTitle, tint = Color.White, modifier = Modifier.size(20.dp))
                            Text(s.abLoopTitle, color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = gestureFeedback != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.72f),
            ) {
                Text(
                    text = gestureFeedback.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
fun AmbientMotionSpectrumBackdrop(
    gradientColors: List<Color>,
    spectrumBands: List<Float>,
    isPlaying: Boolean,
    ambientMotionEnabled: Boolean,
    visualizerEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!ambientMotionEnabled && !visualizerEnabled) return

    val c1 = gradientColors.getOrElse(0) { Color(0xFF28559A) }
    val c2 = gradientColors.getOrElse(1) { Color(0xFF6B9EFF) }
    val c3 = gradientColors.getOrElse(2) { Color(0xFF152949) }

    val transition = rememberInfiniteTransition(label = "orbitune_ambient_motion")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 11000, easing = LinearEasing),
            repeatMode = ComposeRepeatMode.Restart,
        ),
        label = "ambient_drift",
    )
    val energyRaw = remember(spectrumBands, isPlaying) {
        if (!isPlaying || spectrumBands.isEmpty()) 0.08f
        else spectrumBands.take(12).average().toFloat().coerceIn(0.05f, 1f)
    }
    val smoothEnergy by animateFloatAsState(
        targetValue = energyRaw,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "ambient_energy",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        if (ambientMotionEnabled) {
            val motionSpeed = if (isPlaying) 1f else 0.35f
            val angle = drift * motionSpeed
            val glowScale = 1f + smoothEnergy * 0.22f
            val orb1 = Offset(w * (0.28f + 0.18f * cos(angle)), h * (0.22f + 0.10f * sin(angle)))
            val orb2 = Offset(w * (0.74f + 0.16f * sin(angle * 0.85f)), h * (0.64f + 0.12f * cos(angle * 0.7f)))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c2.copy(alpha = (0.22f + smoothEnergy * 0.14f).coerceAtMost(0.42f)), Color.Transparent),
                    center = orb1,
                    radius = w * 0.65f * glowScale,
                ),
                center = orb1,
                radius = w * 0.65f * glowScale,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c1.copy(alpha = 0.24f), c3.copy(alpha = 0.10f), Color.Transparent),
                    center = orb2,
                    radius = w * 0.72f * glowScale,
                ),
                center = orb2,
                radius = w * 0.72f * glowScale,
            )
        }

        if (visualizerEnabled && w > 0f && h > 0f) {
            val barCount = 28
            val barSlot = w / barCount
            val barW = (barSlot * 0.44f).coerceAtLeast(3f)
            val maxBarH = h * 0.14f
            val baseY = h

            // Soft aurora wave mesh at bottom
            val wavePath = Path().apply {
                moveTo(0f, baseY)
                for (i in 0..barCount) {
                    val norm = i.toFloat() / barCount
                    val sym = 1f - abs(norm - 0.5f) * 2f
                    val bandIdx = ((norm * (spectrumBands.size.coerceAtLeast(1) - 1)).roundToInt())
                        .coerceIn(0, (spectrumBands.size - 1).coerceAtLeast(0))
                    val lvl = if (isPlaying && spectrumBands.isNotEmpty()) spectrumBands[bandIdx].coerceIn(0.05f, 1f) else 0.08f
                    val yOff = h - (maxBarH * (0.35f + lvl * 0.85f) * (0.45f + 0.55f * sym))
                    lineTo(norm * w, yOff)
                }
                lineTo(w, baseY)
                close()
            }
            drawPath(
                path = wavePath,
                brush = Brush.verticalGradient(
                    colors = listOf(c2.copy(alpha = 0.20f), Color.Transparent),
                    startY = baseY - maxBarH,
                    endY = baseY,
                ),
            )

            // Crisp translucent spectrum pillars along the lower horizon
            for (i in 0 until barCount) {
                val centerFrac = 1f - abs((i + 0.5f) / barCount - 0.5f) * 1.4f
                val bandIdx = if (spectrumBands.isNotEmpty()) {
                    ((i * spectrumBands.size) / barCount).coerceIn(0, spectrumBands.lastIndex)
                } else 0
                val amp = if (isPlaying && spectrumBands.isNotEmpty()) {
                    spectrumBands[bandIdx].coerceIn(0.06f, 1f)
                } else {
                    0.07f
                }
                val barH = (maxBarH * amp * centerFrac.coerceIn(0.35f, 1f)).coerceAtLeast(6f)
                val x = i * barSlot + (barSlot - barW) / 2f
                drawRoundRect(
                    color = Color.White.copy(alpha = if (isPlaying) 0.13f + amp * 0.12f else 0.06f),
                    topLeft = Offset(x, baseY - barH),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                )
            }
        }
    }
}

@Composable
fun SongMomentsStrip(
    moments: List<SongMoment>,
    currentPositionMs: Long,
    inkColor: Color,
    onSeekTo: (Long) -> Unit,
    onAddMoment: () -> Unit,
    onDeleteMoment: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = inkColor.copy(alpha = 0.14f),
            modifier = Modifier
                .clip(CircleShape)
                .border(1.dp, inkColor.copy(alpha = 0.22f), CircleShape)
                .clickable(onClick = onAddMoment)
                .testTag("add_song_moment_button"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.BookmarkAdd,
                    contentDescription = s.momentsAddAction,
                    tint = inkColor,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = s.momentsAddAction,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = inkColor,
                )
            }
        }

        moments.forEach { moment ->
            val nearCurrent = abs(currentPositionMs - moment.timestampMs) <= 3_000L
            Surface(
                shape = CircleShape,
                color = if (nearCurrent) inkColor.copy(alpha = 0.26f) else inkColor.copy(alpha = 0.10f),
                modifier = Modifier
                    .clip(CircleShape)
                    .border(
                        width = if (nearCurrent) 1.dp else 0.7.dp,
                        color = inkColor.copy(alpha = if (nearCurrent) 0.45f else 0.18f),
                        shape = CircleShape,
                    )
                    .clickable { onSeekTo(moment.timestampMs) }
                    .testTag("song_moment_chip_${moment.id}"),
            ) {
                Row(
                    modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = formatMillis(moment.timestampMs),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (nearCurrent) FontWeight.Bold else FontWeight.Medium,
                        color = inkColor,
                    )
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = s.momentsDeleteCd,
                        tint = inkColor.copy(alpha = 0.65f),
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .clickable { onDeleteMoment(moment.id) },
                    )
                }
            }
        }
    }
}

