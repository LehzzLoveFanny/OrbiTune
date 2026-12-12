package app.orbitune.ui.screens.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import java.io.File
import java.util.Locale
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.orbitune.core.LyricsTranslator
import app.orbitune.data.model.LyricsRenderEngine
import app.orbitune.data.model.LyricsState
import app.orbitune.data.model.NowPlayingConfig
import app.orbitune.data.model.NowPlayingCoverStyle
import app.orbitune.data.model.highResArtworkUrl
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import app.orbitune.playback.PlayerUiState
import app.orbitune.ui.components.AmbientMotionSpectrumBackdrop
import app.orbitune.ui.components.MinimalTransportRow
import app.orbitune.ui.components.PlayerBottomActionBar
import app.orbitune.ui.components.PlayerVolumeBar
import app.orbitune.ui.components.StyledPlayerSeekBar
import app.orbitune.ui.components.SyncedLyricsPanel
import app.orbitune.ui.components.formatMillis
import app.orbitune.ui.components.formatRemainingMillis
import app.orbitune.ui.components.isLightBackdropColor
import app.orbitune.ui.components.shareTrack
import app.orbitune.ui.theme.PlayerFontManager
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlin.math.roundToLong

@Composable
fun FullLyricsScreen(
    playerState: PlayerUiState,
    lyricsState: LyricsState,
    nowPlayingConfig: NowPlayingConfig,
    spectrumBands: List<Float>,
    sleepTimerActive: Boolean,
    onSeekTo: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onUpdateConfig: (NowPlayingConfig) -> Unit,
    onOpenCustomizer: () -> Unit,
    onOpenLyricsSettings: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenShareLyricCard: () -> Unit,
    onClose: () -> Unit,
    onOpenShareSongCard: () -> Unit = onOpenShareLyricCard,
    onSavePerTrackOffset: (Long) -> Unit = {},
    onSearchManualLyrics: (String, String) -> Unit = { _, _ -> },
    onOpenAudioEffects: () -> Unit = {},
    onOpenDrivingMode: () -> Unit = {},
    onOpenLockScreenMode: () -> Unit = {},
    onToggleVocalReducer: () -> Unit = {},
    onOpenLyricVideoStudio: () -> Unit = {},
    onOpenShareLyricCardWithLines: (List<Int>) -> Unit = { onOpenShareLyricCard() },
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val s = LocalAppStrings.current
    val track = playerState.currentTrack

    val resolvedFont = remember(
        nowPlayingConfig.fontPreset,
        nowPlayingConfig.fontWeightLevel,
        nowPlayingConfig.customFontPath,
    ) {
        PlayerFontManager.resolveFont(context, nowPlayingConfig)
    }

    var showSyncPopup by remember { mutableStateOf(false) }
    var showTypographyBar by remember { mutableStateOf(false) }
    var showSearchDialog by remember { mutableStateOf(false) }
    var moreExpanded by remember { mutableStateOf(false) }
    var shareMenuExpanded by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var chordModeEnabled by remember(track?.id) { mutableStateOf(false) }
    var chordTransposeSemitones by remember(track?.id) { mutableStateOf(0) }
    var selectedLineIndices by remember(track?.id, lyricsState.lines.size) { mutableStateOf<Set<Int>>(emptySet()) }
    val selectionMode = selectedLineIndices.isNotEmpty()

    LaunchedEffect(
        showControls,
        nowPlayingConfig.lyricsZenAutoHide,
        playerState.isPlaying,
        showSyncPopup,
        showTypographyBar,
        showSearchDialog,
        moreExpanded,
        shareMenuExpanded,
        selectionMode,
        chordModeEnabled,
    ) {
        if (!nowPlayingConfig.lyricsZenAutoHide || selectionMode) {
            showControls = true
            return@LaunchedEffect
        }
        val dialogOrMenuOpen = showSyncPopup || showTypographyBar || showSearchDialog || moreExpanded || shareMenuExpanded || chordModeEnabled
        if (showControls && playerState.isPlaying && !dialogOrMenuOpen) {
            delay(4_500L)
            showControls = false
        }
    }

    BackHandler {
        if (selectionMode) {
            selectedLineIndices = emptySet()
        } else {
            onClose()
        }
    }

    val primaryTarget = playerState.gradientColors.getOrElse(0) { Color(0xFF1F3B5C) }
    val midTarget = playerState.gradientColors.getOrElse(1) { Color(0xFF3E6CA6) }
    val deepTarget = playerState.gradientColors.getOrElse(2) { Color(0xFF122033) }

    val c1 by animateColorAsState(primaryTarget, animationSpec = tween(700), label = "lyr_c1")
    val c2 by animateColorAsState(midTarget, animationSpec = tween(700), label = "lyr_c2")
    val c3 by animateColorAsState(deepTarget, animationSpec = tween(700), label = "lyr_c3")

    val useLight = remember(c1, nowPlayingConfig.nowPlayingCoverStyle) {
        nowPlayingConfig.nowPlayingCoverStyle == NowPlayingCoverStyle.FULL_BLEED_TOP && isLightBackdropColor(c1)
    }
    val inkColor = if (useLight) Color(0xFF14161B) else Color.White
    val subInkColor = inkColor.copy(alpha = 0.68f)
    val mainScale = nowPlayingConfig.mainTextScale.coerceIn(0.8f, 1.35f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (useLight) {
                    Brush.verticalGradient(listOf(c1, c2.copy(alpha = 0.94f), c1))
                } else {
                    Brush.verticalGradient(listOf(c1, c3, Color(0xFF0A0D14)))
                },
            )
            .windowInsetsPadding(WindowInsets.systemBars)
            .testTag("full_lyrics_screen"),
    ) {
        AmbientMotionSpectrumBackdrop(
            gradientColors = listOf(c1, c2, c3),
            spectrumBands = spectrumBands,
            isPlaying = playerState.isPlaying,
            ambientMotionEnabled = nowPlayingConfig.ambientMotionEnabled,
            visualizerEnabled = nowPlayingConfig.visualizerBackdropEnabled,
        )
        Column(modifier = Modifier.fillMaxSize()) {
            if (lyricsState.isTranslating || lyricsState.isSearchingManual) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = inkColor,
                    trackColor = inkColor.copy(alpha = 0.14f),
                )
            }

            // Compact OrbiTune Top Utility Bar (Lyrics source + Engine switcher + Quick Typography + Karaoke + Search)
            AnimatedVisibility(
                visible = showControls,
                enter = fadeIn(tween(240)) + expandVertically(tween(240)),
                exit = fadeOut(tween(240)) + shrinkVertically(tween(240)),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val sourceLabel = lyricsState.providerName
                            ?.takeIf { it.isNotBlank() }
                            ?.let { formatLocalized(s.lyricsSourceFmt, it) }
                            ?: s.lyricsLabel
                        Surface(
                            shape = CircleShape,
                            color = inkColor.copy(alpha = 0.10f),
                            modifier = Modifier.weight(1f, fill = false).testTag("lyrics_source_chip"),
                        ) {
                            Text(
                                text = sourceLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = subInkColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = inkColor.copy(alpha = 0.10f),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        val entries = LyricsRenderEngine.entries
                                        val next = entries[(entries.indexOf(nowPlayingConfig.lyricsRenderEngine) + 1) % entries.size]
                                        onUpdateConfig(nowPlayingConfig.copy(lyricsRenderEngine = next))
                                    }
                                    .testTag("lyrics_engine_cycle_chip"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = s.lyricsEngineTitle,
                                        tint = inkColor.copy(alpha = 0.85f),
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = s.lyricsRenderEngineLabel(nowPlayingConfig.lyricsRenderEngine),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = inkColor.copy(alpha = 0.90f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            IconButton(
                                onClick = { chordModeEnabled = !chordModeEnabled },
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (chordModeEnabled) inkColor.copy(alpha = 0.28f)
                                        else inkColor.copy(alpha = 0.10f),
                                    )
                                    .testTag("lyrics_chord_mode_toggle"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MusicNote,
                                    contentDescription = s.chordModeTitle,
                                    tint = if (chordModeEnabled) inkColor else inkColor.copy(alpha = 0.78f),
                                    modifier = Modifier.size(17.dp),
                                )
                            }

                            IconButton(
                                onClick = onToggleVocalReducer,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (playerState.vocalReducerEnabled) inkColor.copy(alpha = 0.28f)
                                        else inkColor.copy(alpha = 0.10f),
                                    )
                                    .testTag("lyrics_karaoke_toggle_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Mic,
                                    contentDescription = s.karaokeModeTitle,
                                    tint = if (playerState.vocalReducerEnabled) inkColor else inkColor.copy(alpha = 0.78f),
                                    modifier = Modifier.size(17.dp),
                                )
                            }

                            IconButton(
                                onClick = { showTypographyBar = !showTypographyBar },
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (showTypographyBar) inkColor.copy(alpha = 0.28f)
                                        else inkColor.copy(alpha = 0.10f),
                                    )
                                    .testTag("lyrics_quick_typography_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FormatSize,
                                    contentDescription = s.lyricTextSizeTitle,
                                    tint = inkColor.copy(alpha = 0.88f),
                                    modifier = Modifier.size(17.dp),
                                )
                            }

                            IconButton(
                                onClick = { showSearchDialog = true },
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(inkColor.copy(alpha = 0.10f))
                                    .testTag("lyrics_manual_search_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = s.searchLyricsAction,
                                    tint = inkColor.copy(alpha = 0.88f),
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = chordModeEnabled) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = inkColor.copy(alpha = 0.12f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 4.dp)
                                .testTag("lyrics_chord_transpose_bar"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = formatLocalized(s.chordTransposeFmt, chordTransposeSemitones),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = inkColor,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    IconButton(
                                        onClick = { chordTransposeSemitones = (chordTransposeSemitones - 1).coerceIn(-6, 6) },
                                        modifier = Modifier.size(32.dp).testTag("chord_transpose_down"),
                                    ) {
                                        Icon(Icons.Filled.Remove, contentDescription = "-1", tint = inkColor, modifier = Modifier.size(16.dp))
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = inkColor.copy(alpha = 0.14f),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { chordTransposeSemitones = 0 }
                                            .testTag("chord_transpose_reset"),
                                    ) {
                                        Text(
                                            text = "0",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = inkColor,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { chordTransposeSemitones = (chordTransposeSemitones + 1).coerceIn(-6, 6) },
                                        modifier = Modifier.size(32.dp).testTag("chord_transpose_up"),
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = "+1", tint = inkColor, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = showTypographyBar) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = inkColor.copy(alpha = 0.12f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 4.dp)
                                .testTag("lyrics_quick_typography_panel"),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = s.lyricTextSizeTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = inkColor,
                                    )
                                    Text(
                                        text = "${(nowPlayingConfig.lyricTextScale * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = subInkColor,
                                    )
                                }
                                Slider(
                                    value = nowPlayingConfig.lyricTextScale,
                                    onValueChange = {
                                        onUpdateConfig(nowPlayingConfig.copy(lyricTextScale = it.coerceIn(0.80f, 1.45f)))
                                    },
                                    valueRange = 0.80f..1.45f,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = s.textWeightTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = inkColor,
                                    )
                                    Text(
                                        text = "${nowPlayingConfig.fontWeightLevel}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = subInkColor,
                                    )
                                }
                                Slider(
                                    value = nowPlayingConfig.fontWeightLevel.toFloat(),
                                    onValueChange = {
                                        val snapped = ((it / 100f).roundToLong() * 100).toInt().coerceIn(300, 800)
                                        onUpdateConfig(nowPlayingConfig.copy(fontWeightLevel = snapped))
                                    },
                                    valueRange = 300f..800f,
                                    steps = 4,
                                )
                            }
                        }
                    }
                }
            }

            // Multi-Engine Synced Lyrics Area
            SyncedLyricsPanel(
                lyricsState = lyricsState,
                fontFamily = resolvedFont.fontFamily,
                fontWeight = resolvedFont.fontWeight,
                bottomBlurEnabled = nowPlayingConfig.bottomBlurEnabled,
                blurTintColor = if (useLight) c1 else c3,
                onSeekTo = onSeekTo,
                compactMode = false,
                bottomInsetPadding = 22.dp,
                isLightBackdrop = useLight,
                lyricTextScale = nowPlayingConfig.lyricTextScale,
                renderEngine = nowPlayingConfig.lyricsRenderEngine,
                playbackPositionMs = playerState.positionMs,
                lyricsSyncOffsetMs = nowPlayingConfig.lyricsSyncOffsetMs,
                isPlaying = playerState.isPlaying,
                playbackSpeed = playerState.playbackSpeed,
                onOpenManualSearch = { showSearchDialog = true },
                onSurfaceTap = {
                    if (!selectionMode) {
                        showControls = !showControls
                    }
                },
                chordModeEnabled = chordModeEnabled,
                chordTransposeSemitones = chordTransposeSemitones,
                chordSongSeed = "${track?.title.orEmpty()}_${track?.artist.orEmpty()}",
                selectionMode = selectionMode,
                selectedLineIndices = selectedLineIndices,
                onToggleLineSelection = { idx ->
                    val next = selectedLineIndices.toMutableSet()
                    if (idx in next) {
                        next.remove(idx)
                    } else if (next.size < 5) {
                        next.add(idx)
                    }
                    selectedLineIndices = next
                },
                onEnterSelectionWithLine = { idx ->
                    if (idx !in selectedLineIndices) {
                        selectedLineIndices = (selectedLineIndices + idx).take(5).toSet()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )

            AnimatedVisibility(visible = selectionMode) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = inkColor.copy(alpha = 0.16f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp)
                        .testTag("lyrics_multi_select_bar"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = formatLocalized(s.multiSelectLyricsCountFmt, selectedLineIndices.size),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = inkColor,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val chosenText = selectedLineIndices.sorted()
                                        .mapNotNull { lyricsState.lines.getOrNull(it)?.text }
                                        .joinToString("\n")
                                    if (chosenText.isNotBlank()) {
                                        clipboard.setText(AnnotatedString(chosenText))
                                        Toast.makeText(context, s.lyricsCopiedToast, Toast.LENGTH_SHORT).show()
                                    }
                                    selectedLineIndices = emptySet()
                                },
                                modifier = Modifier.testTag("multi_select_copy_btn"),
                            ) {
                                Text(s.copyActionShort, color = inkColor)
                            }
                            Button(
                                onClick = {
                                    val chosen = selectedLineIndices.sorted()
                                    selectedLineIndices = emptySet()
                                    onOpenShareLyricCardWithLines(chosen)
                                },
                                modifier = Modifier.testTag("multi_select_share_btn"),
                            ) {
                                Text(s.share)
                            }
                            IconButton(
                                onClick = {
                                    selectedLineIndices = emptySet()
                                    onOpenLyricVideoStudio()
                                },
                                modifier = Modifier.size(36.dp).testTag("multi_select_video_btn"),
                            ) {
                                Icon(Icons.Filled.Videocam, contentDescription = s.videoStudioTitle, tint = inkColor, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { selectedLineIndices = emptySet() },
                                modifier = Modifier.size(34.dp).testTag("multi_select_clear_btn"),
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = s.clear, tint = inkColor, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Persistent / Zen-Hideable Minimalist Bottom Deck
            AnimatedVisibility(
                visible = showControls,
                enter = fadeIn(tween(260)) + expandVertically(tween(260)),
                exit = fadeOut(tween(260)) + shrinkVertically(tween(260)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 6.dp),
                ) {
                    // Mini Track Row + Translate + Offset + More
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(inkColor.copy(alpha = 0.12f))
                                .clickable(onClick = onClose),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!track?.thumbnailUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = highResArtworkUrl(track!!.thumbnailUrl, size = 320),
                                    contentDescription = track.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    Icons.Filled.MusicNote,
                                    contentDescription = null,
                                    tint = subInkColor,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClick = onClose),
                        ) {
                            Text(
                                text = track?.title ?: s.lyricsLabel,
                                fontSize = (16f * mainScale).sp,
                                fontFamily = resolvedFont.fontFamily,
                                fontWeight = resolvedFont.fontWeight,
                                color = inkColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = track?.artist ?: "",
                                fontSize = (13f * mainScale).sp,
                                fontFamily = resolvedFont.fontFamily,
                                color = subInkColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        // Translation Toggle Pill
                        IconButton(
                            onClick = {
                                onUpdateConfig(
                                    nowPlayingConfig.copy(
                                        lyricsTranslationEnabled = !nowPlayingConfig.lyricsTranslationEnabled,
                                    ),
                                )
                            },
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("lyrics_translate_toggle"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Translate,
                                contentDescription = s.translateLyricsTitle,
                                tint = if (nowPlayingConfig.lyricsTranslationEnabled) inkColor else inkColor.copy(alpha = 0.44f),
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        // Sync Offset & Quick Options
                        IconButton(
                            onClick = { showSyncPopup = true },
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("lyrics_sync_offset_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Timer,
                                contentDescription = s.syncOffsetTitle,
                                tint = if (nowPlayingConfig.lyricsSyncOffsetMs != 0L) inkColor else inkColor.copy(alpha = 0.56f),
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { moreExpanded = true },
                                modifier = Modifier
                                    .size(42.dp)
                                    .testTag("full_lyrics_more_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MoreHoriz,
                                    contentDescription = s.moreMenuCd,
                                    tint = inkColor.copy(alpha = 0.78f),
                                )
                            }
                            DropdownMenu(
                                expanded = moreExpanded,
                                onDismissRequest = { moreExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(s.searchLyricsAction) },
                                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                    onClick = {
                                        moreExpanded = false
                                        showSearchDialog = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(s.shareSongCard) },
                                    leadingIcon = { Icon(Icons.Filled.PhotoLibrary, contentDescription = null) },
                                    onClick = {
                                        moreExpanded = false
                                        onOpenShareSongCard()
                                    },
                                )
                                if (lyricsState.lines.any { !it.isInstrumental && it.text.isNotBlank() }) {
                                    DropdownMenuItem(
                                        text = { Text(s.shareLyricCard) },
                                        leadingIcon = { Icon(Icons.Filled.Lyrics, contentDescription = null) },
                                        onClick = {
                                            moreExpanded = false
                                            onOpenShareLyricCard()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(s.videoStudioTitle) },
                                        leadingIcon = { Icon(Icons.Filled.Videocam, contentDescription = null) },
                                        onClick = {
                                            moreExpanded = false
                                            onOpenLyricVideoStudio()
                                        },
                                    )
                                }
                                val allLyricsPlain = lyricsState.lines
                                    .filter { !it.isInstrumental && it.text.isNotBlank() }
                                    .joinToString("\n") { it.text }
                                    .ifBlank { lyricsState.plainFallback.orEmpty() }
                                if (allLyricsPlain.isNotBlank()) {
                                    DropdownMenuItem(
                                        text = { Text(s.copyLyricsAction) },
                                        leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                                        onClick = {
                                            moreExpanded = false
                                            clipboard.setText(AnnotatedString(allLyricsPlain))
                                            Toast.makeText(context, s.lyricsCopiedToast, Toast.LENGTH_SHORT).show()
                                        },
                                    )
                                }
                                if (lyricsState.lines.any { !it.isInstrumental && it.text.isNotBlank() }) {
                                    DropdownMenuItem(
                                        text = { Text(s.exportLrcAction) },
                                        leadingIcon = { Icon(Icons.Filled.Download, contentDescription = null) },
                                        onClick = {
                                            moreExpanded = false
                                            val ok = exportLyricsAsLrc(
                                                context = context,
                                                title = track?.title ?: "OrbiTune",
                                                artist = track?.artist.orEmpty(),
                                                lyricsState = lyricsState,
                                                chooserTitle = s.exportLrcAction,
                                            )
                                            if (ok) {
                                                Toast.makeText(context, s.lrcExportedToast, Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(s.audioEffectsTitle) },
                                    leadingIcon = { Icon(Icons.Filled.Speed, contentDescription = null) },
                                    onClick = {
                                        moreExpanded = false
                                        onOpenAudioEffects()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(s.drivingModeTitle) },
                                    leadingIcon = { Icon(Icons.Filled.DirectionsCar, contentDescription = null) },
                                    onClick = {
                                        moreExpanded = false
                                        onOpenDrivingMode()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(s.openLockScreenModeAction) },
                                    leadingIcon = { Icon(Icons.Filled.LockOpen, contentDescription = null) },
                                    onClick = {
                                        moreExpanded = false
                                        onOpenLockScreenMode()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(s.settingsCategoryLyrics) },
                                    leadingIcon = { Icon(Icons.Filled.Translate, contentDescription = null) },
                                    onClick = {
                                        moreExpanded = false
                                        onOpenLyricsSettings()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(s.customizePlayerTitle) },
                                    leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null) },
                                    onClick = {
                                        moreExpanded = false
                                        onOpenCustomizer()
                                    },
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    val dur = playerState.durationMs.coerceAtLeast(1L)
                    val pos = playerState.positionMs.coerceIn(0L, dur)
                    StyledPlayerSeekBar(
                        style = nowPlayingConfig.seekBarStyle,
                        positionMs = pos,
                        durationMs = dur,
                        isPlaying = playerState.isPlaying,
                        spectrumBands = spectrumBands,
                        accentColor = c2,
                        inkColor = inkColor,
                        onSeekTo = onSeekTo,
                        barHeight = 26.dp,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = formatMillis(pos),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = resolvedFont.fontFamily,
                            color = subInkColor,
                        )
                        Text(
                            text = formatRemainingMillis(pos, dur),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = resolvedFont.fontFamily,
                            color = subInkColor,
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    MinimalTransportRow(
                        playerState = playerState,
                        inkColor = inkColor,
                        accentColor = c2,
                        onToggleShuffle = onToggleShuffle,
                        onSkipPrevious = onSkipPrevious,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onCycleRepeat = onCycleRepeat,
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    PlayerVolumeBar(inkColor = inkColor)

                    Spacer(modifier = Modifier.height(6.dp))

                    Box(modifier = Modifier.fillMaxWidth()) {
                        PlayerBottomActionBar(
                            inkColor = inkColor,
                            isLyricsActive = true,
                            sleepTimerActive = sleepTimerActive,
                            onToggleLyrics = onClose,
                            onOpenQueue = onOpenQueue,
                            onOpenShare = { shareMenuExpanded = true },
                            onOpenSleepTimer = onOpenSleepTimer,
                        )
                        DropdownMenu(
                            expanded = shareMenuExpanded,
                            onDismissRequest = { shareMenuExpanded = false },
                        ) {
                            if (track != null) {
                                DropdownMenuItem(
                                    text = { Text(s.shareSongCard) },
                                    leadingIcon = { Icon(Icons.Filled.PhotoLibrary, contentDescription = null) },
                                    onClick = {
                                        shareMenuExpanded = false
                                        onOpenShareSongCard()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(s.shareSongLink) },
                                    leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                    onClick = {
                                        shareMenuExpanded = false
                                        shareTrack(context, track, s)
                                    },
                                )
                            }
                            if (lyricsState.lines.any { !it.isInstrumental && it.text.isNotBlank() }) {
                                DropdownMenuItem(
                                    text = { Text(s.shareLyricCard) },
                                    leadingIcon = { Icon(Icons.Filled.Lyrics, contentDescription = null) },
                                    onClick = {
                                        shareMenuExpanded = false
                                        onOpenShareLyricCard()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(s.videoStudioTitle) },
                                    leadingIcon = { Icon(Icons.Filled.Videocam, contentDescription = null) },
                                    onClick = {
                                        shareMenuExpanded = false
                                        onOpenLyricVideoStudio()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSyncPopup) {
        val activeLineStart = lyricsState.lines.getOrNull(lyricsState.activeLineIndex)?.startMs
        QuickLyricsToolsDialog(
            config = nowPlayingConfig,
            currentPosMs = playerState.positionMs,
            activeLineStartMs = activeLineStart,
            onUpdateConfig = { updated ->
                onUpdateConfig(updated)
                onSavePerTrackOffset(updated.lyricsSyncOffsetMs)
            },
            onOpenFullLyricsSettings = {
                showSyncPopup = false
                onOpenLyricsSettings()
            },
            onDismiss = { showSyncPopup = false },
        )
    }

    if (showSearchDialog) {
        ManualLyricsSearchDialog(
            initialTitle = track?.title.orEmpty(),
            initialArtist = track?.artist.orEmpty(),
            isSearching = lyricsState.isSearchingManual,
            errorMessage = lyricsState.manualSearchError,
            onSearch = { qTitle, qArtist ->
                onSearchManualLyrics(qTitle, qArtist)
                showSearchDialog = false
            },
            onDismiss = { showSearchDialog = false },
        )
    }
}

@Composable
private fun QuickLyricsToolsDialog(
    config: NowPlayingConfig,
    currentPosMs: Long,
    activeLineStartMs: Long?,
    onUpdateConfig: (NowPlayingConfig) -> Unit,
    onOpenFullLyricsSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalAppStrings.current
    val offsetSec = config.lyricsSyncOffsetMs / 1000f

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = s.syncOffsetTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatLocalized(s.syncOffsetFmt, offsetSec),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                val next = (config.lyricsSyncOffsetMs - 250L).coerceIn(-4000L, 4000L)
                                onUpdateConfig(config.copy(lyricsSyncOffsetMs = next))
                            },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("-0.25s")
                        }
                        OutlinedButton(
                            onClick = {
                                val next = (config.lyricsSyncOffsetMs + 250L).coerceIn(-4000L, 4000L)
                                onUpdateConfig(config.copy(lyricsSyncOffsetMs = next))
                            },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("+0.25s")
                        }
                    }
                }
                if (activeLineStartMs != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            val snapped = (((activeLineStartMs - currentPosMs) / 50.0).roundToLong() * 50L)
                                .coerceIn(-4000L, 4000L)
                            onUpdateConfig(config.copy(lyricsSyncOffsetMs = snapped))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("lyrics_visual_sync_here"),
                    ) {
                        Text(s.visualSyncHere)
                    }
                }
                Slider(
                    value = offsetSec.coerceIn(-4.0f, 4.0f),
                    onValueChange = { value ->
                        val snapped = (value * 10f).roundToLong() * 100L
                        onUpdateConfig(config.copy(lyricsSyncOffsetMs = snapped))
                    },
                    valueRange = -4.0f..4.0f,
                )

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = s.lyricsEngineTitle,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LyricsRenderEngine.entries.forEach { engine ->
                        val selected = engine == config.lyricsRenderEngine
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onUpdateConfig(config.copy(lyricsRenderEngine = engine))
                                },
                        ) {
                            Text(
                                text = s.lyricsRenderEngineLabel(engine),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(s.romanizationTitle, style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = config.lyricsRomanizationEnabled,
                        onCheckedChange = { onUpdateConfig(config.copy(lyricsRomanizationEnabled = it)) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(s.lyricsZenAutoHideTitle, style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = config.lyricsZenAutoHide,
                        onCheckedChange = { onUpdateConfig(config.copy(lyricsZenAutoHide = it)) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${s.translationTargetLangTitle}: ${LyricsTranslator.languageLabel(config.lyricsTranslationLang)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(
                        onClick = { onUpdateConfig(config.copy(lyricsSyncOffsetMs = 0L)) },
                    ) {
                        Text(s.resetOffset)
                    }
                    Row {
                        TextButton(onClick = onOpenFullLyricsSettings) {
                            Text(s.settingsCategoryLyrics)
                        }
                        TextButton(onClick = onDismiss) {
                            Text(s.close)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualLyricsSearchDialog(
    initialTitle: String,
    initialArtist: String,
    isSearching: Boolean,
    errorMessage: String?,
    onSearch: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalAppStrings.current
    var titleQuery by remember(initialTitle) { mutableStateOf(initialTitle) }
    var artistQuery by remember(initialArtist) { mutableStateOf(initialArtist) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("manual_lyrics_search_dialog"),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = s.searchLyricsTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = titleQuery,
                    onValueChange = { titleQuery = it },
                    label = { Text(s.searchLyricsHintTitle) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_lyrics_title_input"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = artistQuery,
                    onValueChange = { artistQuery = it },
                    label = { Text(s.searchLyricsHintArtist) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_lyrics_artist_input"),
                )

                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(s.cancel)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSearch(titleQuery, artistQuery) },
                        enabled = !isSearching && (titleQuery.isNotBlank() || artistQuery.isNotBlank()),
                        modifier = Modifier.testTag("manual_lyrics_submit_button"),
                    ) {
                        if (isSearching) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(s.searchLyricsAction)
                    }
                }
            }
        }
    }
}

private fun exportLyricsAsLrc(
    context: Context,
    title: String,
    artist: String,
    lyricsState: LyricsState,
    chooserTitle: String,
): Boolean = runCatching {
    val lines = lyricsState.lines.filter { !it.isInstrumental && it.text.isNotBlank() }
    if (lines.isEmpty()) return false
    val sb = StringBuilder()
    sb.append("[ti:").append(title).append("]\n")
    if (artist.isNotBlank()) sb.append("[ar:").append(artist).append("]\n")
    sb.append("[by:OrbiTune]\n")
    lines.forEach { line ->
        val ms = line.startMs.coerceAtLeast(0L)
        val min = (ms / 60_000L)
        val sec = (ms % 60_000L) / 1000L
        val cs = (ms % 1000L) / 10L
        sb.append(String.format(Locale.US, "[%02d:%02d.%02d]%s\n", min, sec, cs, line.text))
    }
    val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
    val safeName = title.replace(Regex("[^A-Za-z0-9_-]"), "_").take(36).ifBlank { "orbitune_lyrics" }
    val lrcFile = File(dir, "$safeName.lrc")
    lrcFile.writeText(sb.toString(), Charsets.UTF_8)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", lrcFile)
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "$title - $artist.lrc")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
    true
}.getOrDefault(false)

