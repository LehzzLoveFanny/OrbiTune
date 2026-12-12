package app.orbitune.ui.screens.player

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QueuePlayNext
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orbitune.data.model.LandscapeLyricsSide
import app.orbitune.data.model.LyricsState
import app.orbitune.data.model.NowPlayingConfig
import app.orbitune.data.model.NowPlayingCoverStyle
import app.orbitune.data.model.SongMoment
import app.orbitune.data.model.Track
import app.orbitune.data.model.highResArtworkUrl
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import app.orbitune.playback.PlayerUiState
import app.orbitune.ui.components.AmbientMotionSpectrumBackdrop
import app.orbitune.ui.components.BottomFrostedBlurOverlay
import app.orbitune.ui.components.MinimalTransportRow
import app.orbitune.ui.components.PlayerBottomActionBar
import app.orbitune.ui.components.PlayerVolumeBar
import app.orbitune.ui.components.SingleLineSyncedLyricText
import app.orbitune.ui.components.SongMomentsStrip
import app.orbitune.ui.components.StyledPlayerSeekBar
import app.orbitune.ui.components.SyncedLyricsPanel
import app.orbitune.ui.components.formatMillis
import app.orbitune.ui.components.formatRemainingMillis
import app.orbitune.ui.components.isLightBackdropColor
import app.orbitune.ui.components.shareTrack
import app.orbitune.ui.theme.PlayerFontManager
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NowPlayingScreen(
    playerState: PlayerUiState,
    lyricsState: LyricsState,
    nowPlayingConfig: NowPlayingConfig,
    spectrumBands: List<Float>,
    sleepTimerActive: Boolean,
    isFavorite: Boolean,
    isDownloaded: Boolean,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onOpenFullLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenCustomizer: () -> Unit,
    onOpenLyricsSettings: () -> Unit,
    onOpenShareLyricCard: () -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onViewArtist: (Track) -> Unit,
    onViewAlbum: (Track) -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenAudioEffects: () -> Unit = {},
    onOpenDrivingMode: () -> Unit = {},
    onToggleAbLoop: () -> Unit = {},
    onOpenLockScreenMode: () -> Unit = {},
    moments: List<SongMoment> = emptyList(),
    onAddMoment: () -> Unit = {},
    onDeleteMoment: (Long) -> Unit = {},
    nextTrack: Track? = null,
    onOpenShareSongCard: () -> Unit = onOpenShareLyricCard,
    onOpenLyricVideoStudio: () -> Unit = {},
) {
    val track = playerState.currentTrack
    if (track == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    val context = LocalContext.current
    val s = LocalAppStrings.current
    var menuExpanded by remember { mutableStateOf(false) }
    var shareMenuExpanded by remember { mutableStateOf(false) }
    var seekFeedbackLabel by remember { mutableStateOf<String?>(null) }
    var seekFeedbackForward by remember { mutableStateOf(true) }
    var heartBurstVisible by remember { mutableStateOf(false) }
    var dismissedUpNextForTrackId by remember(track.id) { mutableStateOf<String?>(null) }
    var lastHapticPulseMs by remember { mutableStateOf(0L) }

    val highResCoverUrl = remember(track.thumbnailUrl) {
        highResArtworkUrl(track.thumbnailUrl, size = 1080)
    }

    val bassEnergy = remember(spectrumBands, playerState.isPlaying) {
        if (!playerState.isPlaying || spectrumBands.isEmpty()) 0f
        else ((spectrumBands.getOrElse(0) { 0f } + spectrumBands.getOrElse(1) { 0f }) * 0.5f).coerceIn(0f, 1f)
    }
    val reactiveCoverGlow by animateFloatAsState(
        targetValue = bassEnergy,
        animationSpec = tween(durationMillis = 90),
        label = "reactive_cover_glow",
    )

    LaunchedEffect(bassEnergy, nowPlayingConfig.hapticBassPulseEnabled, playerState.isPlaying) {
        if (nowPlayingConfig.hapticBassPulseEnabled && playerState.isPlaying && bassEnergy > 0.72f) {
            val now = android.os.SystemClock.elapsedRealtime()
            if (now - lastHapticPulseMs >= 240L) {
                lastHapticPulseMs = now
                triggerBassHapticPulse(context, ((bassEnergy - 0.55f) / 0.45f).coerceIn(0.25f, 1f))
            }
        }
    }

    LaunchedEffect(seekFeedbackLabel) {
        if (seekFeedbackLabel != null) {
            delay(750L)
            seekFeedbackLabel = null
        }
    }
    LaunchedEffect(heartBurstVisible) {
        if (heartBurstVisible) {
            delay(700L)
            heartBurstVisible = false
        }
    }

    val resolvedFont = remember(
        nowPlayingConfig.fontPreset,
        nowPlayingConfig.fontWeightLevel,
        nowPlayingConfig.customFontPath,
    ) {
        PlayerFontManager.resolveFont(context, nowPlayingConfig)
    }

    BackHandler(onBack = onClose)

    val targetPrimary = playerState.gradientColors.getOrElse(0) { Color(0xFF1F3B5C) }
    val targetMid = playerState.gradientColors.getOrElse(1) { Color(0xFF3E6CA6) }
    val targetDeep = playerState.gradientColors.getOrElse(2) { Color(0xFF122033) }

    val primaryColor by animateColorAsState(targetPrimary, animationSpec = tween(750), label = "np_c1")
    val midColor by animateColorAsState(targetMid, animationSpec = tween(750), label = "np_c2")
    val deepColor by animateColorAsState(targetDeep, animationSpec = tween(750), label = "np_c3")

    val isFullBleed = nowPlayingConfig.nowPlayingCoverStyle == NowPlayingCoverStyle.FULL_BLEED_TOP
    val isLightBackdrop = remember(primaryColor, isFullBleed) {
        if (isFullBleed) isLightBackdropColor(primaryColor) else false
    }
    val inkColor = if (isLightBackdrop) Color(0xFF14161B) else Color.White
    val subInkColor = inkColor.copy(alpha = 0.68f)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isFullBleed) primaryColor else Color(0xFF0A0D14))
            .testTag("now_playing_screen"),
    ) {
        val isLandscape = maxWidth > maxHeight && maxWidth >= 560.dp

        // Background canvas / gradient (always drawn BEFORE Full-Bleed cover so artwork stays razor-sharp!)
        if (!nowPlayingConfig.customWallpaperUri.isNullOrBlank()) {
            AsyncImage(
                model = nowPlayingConfig.customWallpaperUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.46f)),
            )
        } else if (isFullBleed && !isLandscape) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to primaryColor,
                            0.55f to primaryColor,
                            1.0f to midColor.copy(alpha = 0.92f),
                        ),
                    ),
            )
        } else {
            // Classic / Landscape Fluid Apple Music Gradient
            val fluidTransition = rememberInfiniteTransition(label = "apple_fluid_bg")
            val phase by fluidTransition.animateFloat(
                initialValue = 0f,
                targetValue = (2 * Math.PI).toFloat(),
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 12000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "fluid_phase",
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRect(
                    brush = Brush.verticalGradient(listOf(deepColor, primaryColor.copy(alpha = 0.85f), Color(0xFF0A0D14))),
                )
                val blob1Center = Offset(
                    x = w * (0.35f + 0.25f * cos(phase)),
                    y = h * (0.28f + 0.14f * sin(phase)),
                )
                val blob2Center = Offset(
                    x = w * (0.68f + 0.22f * sin(phase * 0.8f)),
                    y = h * (0.58f + 0.16f * cos(phase * 0.8f)),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(midColor.copy(alpha = 0.72f), Color.Transparent),
                        center = blob1Center,
                        radius = w * 0.75f,
                    ),
                    center = blob1Center,
                    radius = w * 0.75f,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryColor.copy(alpha = 0.65f), Color.Transparent),
                        center = blob2Center,
                        radius = w * 0.80f,
                    ),
                    center = blob2Center,
                    radius = w * 0.80f,
                )
            }
        }

        // Ambient glow sits BEHIND the Full-Bleed artwork so the album cover is never hazed or washed out
        AmbientMotionSpectrumBackdrop(
            gradientColors = listOf(primaryColor, midColor, deepColor),
            spectrumBands = spectrumBands,
            isPlaying = playerState.isPlaying,
            ambientMotionEnabled = nowPlayingConfig.ambientMotionEnabled,
            visualizerEnabled = nowPlayingConfig.visualizerBackdropEnabled,
        )

        if (isFullBleed && !isLandscape) {
            // Full-bleed top cover fading seamlessly into backdrop color
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.60f)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                0.0f to Color.Black,
                                0.68f to Color.Black,
                                0.90f to Color.Black.copy(alpha = 0.35f),
                                1.0f to Color.Transparent,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
            ) {
                if (highResCoverUrl.isNotBlank()) {
                    AsyncImage(
                        model = highResCoverUrl,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(deepColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.MusicNote,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.5f),
                            modifier = Modifier.size(96.dp),
                        )
                    }
                }
                // Double-tap left/right to seek +-10s, center to Like, long press to bookmark Song Moment
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(track.id, playerState.positionMs, playerState.durationMs, isFavorite) {
                            detectTapGestures(
                                onDoubleTap = { offset ->
                                    val frac = offset.x / size.width.coerceAtLeast(1)
                                    if (frac in 0.30f..0.70f) {
                                        if (!isFavorite) onToggleFavorite(track)
                                        heartBurstVisible = true
                                    } else {
                                        val dur = playerState.durationMs.coerceAtLeast(1L)
                                        val cur = playerState.positionMs.coerceIn(0L, dur)
                                        val isRight = frac > 0.70f
                                        val target = if (isRight) {
                                            (cur + 10_000L).coerceAtMost(dur)
                                        } else {
                                            (cur - 10_000L).coerceAtLeast(0L)
                                        }
                                        onSeekTo(target)
                                        seekFeedbackForward = isRight
                                        seekFeedbackLabel = if (isRight) "+10s" else "-10s"
                                    }
                                },
                                onLongPress = { onAddMoment() },
                            )
                        },
                )
                androidx.compose.animation.AnimatedVisibility(
                    visible = seekFeedbackLabel != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (seekFeedbackForward) Icons.Filled.FastForward else Icons.Filled.FastRewind,
                                contentDescription = if (seekFeedbackForward) s.quickSeekForwardCd else s.quickSeekBackwardCd,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = seekFeedbackLabel.orEmpty(),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = heartBurstVisible,
                    enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                    exit = scaleOut() + fadeOut(),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = s.likeSongCd,
                        tint = Color(0xFFFF4D6D),
                        modifier = Modifier.size(72.dp),
                    )
                }
                // Subtle top scrim so "Sedang diputar" header stays crisp over bright cover tops
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.42f), Color.Transparent),
                            ),
                        ),
                )
            }
        }

        if (nowPlayingConfig.bottomBlurEnabled && (!isFullBleed || isLandscape)) {
            BottomFrostedBlurOverlay(
                tintColor = deepColor,
                height = 68.dp,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        val mainScale = nowPlayingConfig.mainTextScale.coerceIn(0.8f, 1.35f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(horizontal = if (isLandscape) 20.dp else 22.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (isLandscape) {
                ClassicNowPlayingTopBar(
                    albumName = track.album,
                    fontFamily = resolvedFont.fontFamily,
                    inkColor = Color.White,
                    onClose = onClose,
                    onOpenCustomizer = onOpenCustomizer,
                    onOpenQueue = onOpenQueue,
                    menuExpanded = menuExpanded,
                    onMenuExpandedChange = { menuExpanded = it },
                )
                NowPlayingOptionsMenu(
                    expanded = menuExpanded,
                    onDismiss = { menuExpanded = false },
                    track = track,
                    isDownloaded = isDownloaded,
                    onDownloadTrack = onDownloadTrack,
                    onDeleteDownload = onDeleteDownload,
                    onAddToPlaylist = onAddToPlaylist,
                    onPlayNext = onPlayNext,
                    onShareLink = { shareTrack(context, track, s) },
                    onOpenShareLyricCard = onOpenShareLyricCard,
                    onOpenShareSongCard = onOpenShareSongCard,
                    onViewArtist = onViewArtist,
                    onViewAlbum = onViewAlbum,
                    onOpenCustomizer = onOpenCustomizer,
                    onOpenLyricsSettings = onOpenLyricsSettings,
                    onOpenSleepTimer = onOpenSleepTimer,
                    onOpenEqualizer = onOpenEqualizer,
                    onOpenAudioEffects = onOpenAudioEffects,
                    onOpenDrivingMode = onOpenDrivingMode,
                    onToggleAbLoop = onToggleAbLoop,
                    onOpenLockScreenMode = onOpenLockScreenMode,
                    onOpenLyricVideoStudio = onOpenLyricVideoStudio,
                )
                LandscapeNowPlayingBody(
                    track = track,
                    playerState = playerState,
                    lyricsState = lyricsState,
                    nowPlayingConfig = nowPlayingConfig,
                    spectrumBands = spectrumBands,
                    moments = moments,
                    reactiveCoverGlow = reactiveCoverGlow,
                    fontFamily = resolvedFont.fontFamily,
                    fontWeight = resolvedFont.fontWeight,
                    isFavorite = isFavorite,
                    blurTintColor = deepColor,
                    onToggleFavorite = { onToggleFavorite(track) },
                    onSeekTo = onSeekTo,
                    onToggleShuffle = onToggleShuffle,
                    onSkipPrevious = onSkipPrevious,
                    onTogglePlayPause = onTogglePlayPause,
                    onSkipNext = onSkipNext,
                    onCycleRepeat = onCycleRepeat,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 4.dp, bottom = 6.dp),
                )
            } else if (isFullBleed) {
                // Reference Image 1 Header (Left-aligned "Sedang diputar" + Album Title, subtle action buttons right)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s.nowPlayingBadge.lowercase().replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = resolvedFont.fontFamily,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.88f),
                        )
                        Text(
                            text = track.album?.takeIf { it.isNotBlank() } ?: track.artist,
                            fontSize = (20f * mainScale).sp,
                            fontFamily = resolvedFont.fontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onOpenCustomizer,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("now_playing_customize_button"),
                        ) {
                            Icon(
                                Icons.Filled.Tune,
                                contentDescription = s.customizePlayerCd,
                                tint = Color.White.copy(alpha = 0.90f),
                            )
                        }
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("now_playing_close"),
                        ) {
                            Icon(
                                Icons.Filled.KeyboardArrowDown,
                                contentDescription = s.closePlayerCd,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }

                // Transparent Spacer letting Full-Bleed Artwork shine cleanly
                Spacer(modifier = Modifier.weight(1f))

                // Lower Control Deck anchored cleanly in the Cover-Matched Lower Half (Ref Image 1)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .padding(bottom = 6.dp),
                ) {
                    // Track Title + Artist Left | Circular Favorite & More Buttons Right
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                fontSize = (21f * mainScale).sp,
                                fontFamily = resolvedFont.fontFamily,
                                fontWeight = resolvedFont.fontWeight,
                                color = inkColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = track.artist,
                                fontSize = (15f * mainScale).sp,
                                fontFamily = resolvedFont.fontFamily,
                                color = subInkColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(inkColor.copy(alpha = 0.11f))
                                    .clickable { onToggleFavorite(track) }
                                    .testTag("now_playing_like_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                    contentDescription = if (isFavorite) s.removeFromFavoritesCd else s.likeSongCd,
                                    tint = if (isFavorite && !isLightBackdrop) Color(0xFFFF4D6D) else inkColor,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            Box {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(inkColor.copy(alpha = 0.11f))
                                        .clickable { menuExpanded = true }
                                        .testTag("now_playing_more_menu"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MoreHoriz,
                                        contentDescription = s.moreMenuCd,
                                        tint = inkColor,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                NowPlayingOptionsMenu(
                                    expanded = menuExpanded,
                                    onDismiss = { menuExpanded = false },
                                    track = track,
                                    isDownloaded = isDownloaded,
                                    onDownloadTrack = onDownloadTrack,
                                    onDeleteDownload = onDeleteDownload,
                                    onAddToPlaylist = onAddToPlaylist,
                                    onPlayNext = onPlayNext,
                                    onShareLink = { shareTrack(context, track, s) },
                                    onOpenShareLyricCard = onOpenShareLyricCard,
                                    onOpenShareSongCard = onOpenShareSongCard,
                                    onOpenLyricVideoStudio = onOpenLyricVideoStudio,
                                    onViewArtist = onViewArtist,
                                    onViewAlbum = onViewAlbum,
                                    onOpenCustomizer = onOpenCustomizer,
                                    onOpenLyricsSettings = onOpenLyricsSettings,
                                    onOpenSleepTimer = onOpenSleepTimer,
                                    onOpenEqualizer = onOpenEqualizer,
                                    onOpenAudioEffects = onOpenAudioEffects,
                                    onOpenDrivingMode = onOpenDrivingMode,
                                    onToggleAbLoop = onToggleAbLoop,
                                    onOpenLockScreenMode = onOpenLockScreenMode,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Minimalist card-free 1-line synced lyric preview (tap -> Full Lyrics)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenFullLyrics)
                            .padding(vertical = 4.dp)
                            .testTag("now_playing_lyric_strip"),
                    ) {
                        SingleLineSyncedLyricText(
                            lyricsState = lyricsState,
                            fontFamily = resolvedFont.fontFamily,
                            fontWeight = resolvedFont.fontWeight,
                            isLightBackdrop = isLightBackdrop,
                            lyricTextScale = nowPlayingConfig.lyricTextScale,
                            playbackPositionMs = playerState.positionMs,
                            lyricsSyncOffsetMs = nowPlayingConfig.lyricsSyncOffsetMs,
                            isPlaying = playerState.isPlaying,
                            playbackSpeed = playerState.playbackSpeed,
                        )
                    }

                    NowPlayingStatusPillsRow(
                        playerState = playerState,
                        inkColor = inkColor,
                        onOpenAudioEffects = onOpenAudioEffects,
                        onToggleAbLoop = onToggleAbLoop,
                    )

                    SongMomentsStrip(
                        moments = moments,
                        currentPositionMs = playerState.positionMs,
                        inkColor = inkColor,
                        onSeekTo = onSeekTo,
                        onAddMoment = onAddMoment,
                        onDeleteMoment = onDeleteMoment,
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    val dur = playerState.durationMs.coerceAtLeast(1L)
                    val pos = playerState.positionMs.coerceIn(0L, dur)
                    StyledPlayerSeekBar(
                        style = nowPlayingConfig.seekBarStyle,
                        positionMs = pos,
                        durationMs = dur,
                        isPlaying = playerState.isPlaying,
                        spectrumBands = spectrumBands,
                        accentColor = midColor,
                        inkColor = inkColor,
                        onSeekTo = onSeekTo,
                        barHeight = 26.dp,
                        moments = moments,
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

                    if (!playerState.errorMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = playerState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isLightBackdrop) Color(0xFFB3261E) else Color(0xFFFFB4AB),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    MinimalTransportRow(
                        playerState = playerState,
                        inkColor = inkColor,
                        accentColor = midColor,
                        onToggleShuffle = onToggleShuffle,
                        onSkipPrevious = onSkipPrevious,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onCycleRepeat = onCycleRepeat,
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    PlayerVolumeBar(inkColor = inkColor)

                    Spacer(modifier = Modifier.height(8.dp))

                    Box(modifier = Modifier.fillMaxWidth()) {
                        PlayerBottomActionBar(
                            inkColor = inkColor,
                            isLyricsActive = false,
                            sleepTimerActive = sleepTimerActive,
                            onToggleLyrics = onOpenFullLyrics,
                            onOpenQueue = onOpenQueue,
                            onOpenShare = { shareMenuExpanded = true },
                            onOpenSleepTimer = onOpenSleepTimer,
                        )
                        DropdownMenu(
                            expanded = shareMenuExpanded,
                            onDismissRequest = { shareMenuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(s.shareSongCard) },
                                leadingIcon = { Icon(Icons.Filled.Smartphone, contentDescription = null) },
                                onClick = {
                                    shareMenuExpanded = false
                                    onOpenShareSongCard()
                                },
                            )
                            if (lyricsState.lines.isNotEmpty()) {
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
                            DropdownMenuItem(
                                text = { Text(s.shareSongLink) },
                                leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                onClick = {
                                    shareMenuExpanded = false
                                    shareTrack(context, track, s)
                                },
                            )
                        }
                    }
                }
            } else {
                // CLASSIC_CARD Portrait Mode
                ClassicNowPlayingTopBar(
                    albumName = track.album,
                    fontFamily = resolvedFont.fontFamily,
                    inkColor = Color.White,
                    onClose = onClose,
                    onOpenCustomizer = onOpenCustomizer,
                    onOpenQueue = onOpenQueue,
                    menuExpanded = menuExpanded,
                    onMenuExpandedChange = { menuExpanded = it },
                )
                NowPlayingOptionsMenu(
                    expanded = menuExpanded,
                    onDismiss = { menuExpanded = false },
                    track = track,
                    isDownloaded = isDownloaded,
                    onDownloadTrack = onDownloadTrack,
                    onDeleteDownload = onDeleteDownload,
                    onAddToPlaylist = onAddToPlaylist,
                    onPlayNext = onPlayNext,
                    onShareLink = { shareTrack(context, track, s) },
                    onOpenShareLyricCard = onOpenShareLyricCard,
                    onOpenShareSongCard = onOpenShareSongCard,
                    onViewArtist = onViewArtist,
                    onViewAlbum = onViewAlbum,
                    onOpenCustomizer = onOpenCustomizer,
                    onOpenLyricsSettings = onOpenLyricsSettings,
                    onOpenSleepTimer = onOpenSleepTimer,
                    onOpenEqualizer = onOpenEqualizer,
                    onOpenAudioEffects = onOpenAudioEffects,
                    onOpenDrivingMode = onOpenDrivingMode,
                    onToggleAbLoop = onToggleAbLoop,
                    onOpenLockScreenMode = onOpenLockScreenMode,
                    onOpenLyricVideoStudio = onOpenLyricVideoStudio,
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .widthIn(max = 460.dp)
                        .padding(bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly,
                ) {
                    val artworkBoxModifier = Modifier
                        .weight(1f, fill = false)
                        .padding(vertical = 8.dp)
                        .widthIn(max = 310.dp)
                        .fillMaxWidth(0.84f)
                        .aspectRatio(1f)
                    Box(
                        modifier = artworkBoxModifier.pointerInput(track.id, playerState.positionMs, playerState.durationMs, isFavorite) {
                            detectTapGestures(
                                onDoubleTap = { offset ->
                                    val frac = offset.x / size.width.coerceAtLeast(1)
                                    if (frac in 0.30f..0.70f) {
                                        if (!isFavorite) onToggleFavorite(track)
                                        heartBurstVisible = true
                                    } else {
                                        val dur = playerState.durationMs.coerceAtLeast(1L)
                                        val cur = playerState.positionMs.coerceIn(0L, dur)
                                        val isRight = frac > 0.70f
                                        val target = if (isRight) {
                                            (cur + 10_000L).coerceAtMost(dur)
                                        } else {
                                            (cur - 10_000L).coerceAtLeast(0L)
                                        }
                                        onSeekTo(target)
                                        seekFeedbackForward = isRight
                                        seekFeedbackLabel = if (isRight) "+10s" else "-10s"
                                    }
                                },
                                onLongPress = { onAddMoment() },
                            )
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (nowPlayingConfig.nowPlayingCoverStyle == NowPlayingCoverStyle.VINYL_DISC) {
                            VinylDiscCoverArt(
                                track = track,
                                isPlaying = playerState.isPlaying,
                                accentColor = midColor,
                                reactiveGlow = reactiveCoverGlow,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            TrackCoverCard(
                                track = track,
                                cornerRadius = 26.dp,
                                iconSize = 80.dp,
                                accentColor = midColor,
                                reactiveGlow = reactiveCoverGlow,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = seekFeedbackLabel != null,
                            enter = fadeIn(),
                            exit = fadeOut(),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.7f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = if (seekFeedbackForward) Icons.Filled.FastForward else Icons.Filled.FastRewind,
                                        contentDescription = if (seekFeedbackForward) s.quickSeekForwardCd else s.quickSeekBackwardCd,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(seekFeedbackLabel.orEmpty(), color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = heartBurstVisible,
                            enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                            exit = scaleOut() + fadeOut(),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Favorite,
                                contentDescription = s.likeSongCd,
                                tint = Color(0xFFFF4D6D),
                                modifier = Modifier.size(68.dp),
                            )
                        }
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    fontSize = (21f * mainScale).sp,
                                    fontFamily = resolvedFont.fontFamily,
                                    fontWeight = resolvedFont.fontWeight,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = track.artist,
                                    fontSize = (15f * mainScale).sp,
                                    fontFamily = resolvedFont.fontFamily,
                                    color = Color.White.copy(alpha = 0.74f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { onToggleFavorite(track) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("now_playing_like_button"),
                            ) {
                                Icon(
                                    imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                    contentDescription = if (isFavorite) s.removeFromFavoritesCd else s.likeSongCd,
                                    tint = if (isFavorite) Color(0xFFFF4D6D) else Color.White,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenFullLyrics)
                                .padding(vertical = 4.dp)
                                .testTag("now_playing_lyric_strip"),
                        ) {
                            SingleLineSyncedLyricText(
                                lyricsState = lyricsState,
                                fontFamily = resolvedFont.fontFamily,
                                fontWeight = resolvedFont.fontWeight,
                                isLightBackdrop = false,
                                lyricTextScale = nowPlayingConfig.lyricTextScale,
                                playbackPositionMs = playerState.positionMs,
                                lyricsSyncOffsetMs = nowPlayingConfig.lyricsSyncOffsetMs,
                                isPlaying = playerState.isPlaying,
                                playbackSpeed = playerState.playbackSpeed,
                            )
                        }

                        NowPlayingStatusPillsRow(
                            playerState = playerState,
                            inkColor = Color.White,
                            onOpenAudioEffects = onOpenAudioEffects,
                            onToggleAbLoop = onToggleAbLoop,
                        )

                        SongMomentsStrip(
                            moments = moments,
                            currentPositionMs = playerState.positionMs,
                            inkColor = Color.White,
                            onSeekTo = onSeekTo,
                            onAddMoment = onAddMoment,
                            onDeleteMoment = onDeleteMoment,
                        )
                    }

                    val dur = playerState.durationMs.coerceAtLeast(1L)
                    val pos = playerState.positionMs.coerceIn(0L, dur)
                    Column(modifier = Modifier.fillMaxWidth()) {
                        StyledPlayerSeekBar(
                            style = nowPlayingConfig.seekBarStyle,
                            positionMs = pos,
                            durationMs = dur,
                            isPlaying = playerState.isPlaying,
                            spectrumBands = spectrumBands,
                            onSeekTo = onSeekTo,
                            barHeight = 28.dp,
                            moments = moments,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                formatMillis(pos),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = resolvedFont.fontFamily,
                                color = Color.White.copy(alpha = 0.75f),
                            )
                            Text(
                                formatRemainingMillis(pos, dur),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = resolvedFont.fontFamily,
                                color = Color.White.copy(alpha = 0.75f),
                            )
                        }
                    }

                    MinimalTransportRow(
                        playerState = playerState,
                        inkColor = Color.White,
                        accentColor = midColor,
                        onToggleShuffle = onToggleShuffle,
                        onSkipPrevious = onSkipPrevious,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onCycleRepeat = onCycleRepeat,
                    )

                    PlayerVolumeBar(inkColor = Color.White)

                    Box(modifier = Modifier.fillMaxWidth()) {
                        PlayerBottomActionBar(
                            inkColor = Color.White,
                            isLyricsActive = false,
                            sleepTimerActive = sleepTimerActive,
                            onToggleLyrics = onOpenFullLyrics,
                            onOpenQueue = onOpenQueue,
                            onOpenShare = { shareMenuExpanded = true },
                            onOpenSleepTimer = onOpenSleepTimer,
                        )
                        DropdownMenu(
                            expanded = shareMenuExpanded,
                            onDismissRequest = { shareMenuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(s.shareSongCard) },
                                leadingIcon = { Icon(Icons.Filled.Smartphone, contentDescription = null) },
                                onClick = {
                                    shareMenuExpanded = false
                                    onOpenShareSongCard()
                                },
                            )
                            if (lyricsState.lines.isNotEmpty()) {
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
                            DropdownMenuItem(
                                text = { Text(s.shareSongLink) },
                                leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                onClick = {
                                    shareMenuExpanded = false
                                    shareTrack(context, track, s)
                                },
                            )
                        }
                    }
                }
            }
        }

        // Up Next Floating Pill in the final 15 seconds
        val remainingMs = (playerState.durationMs - playerState.positionMs)
        val showUpNextPill = nextTrack != null &&
            playerState.durationMs > 20_000L &&
            remainingMs in 1_000L..15_000L &&
            dismissedUpNextForTrackId != track.id
        androidx.compose.animation.AnimatedVisibility(
            visible = showUpNextPill,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(top = 66.dp, start = 18.dp, end = 18.dp),
        ) {
            if (nextTrack != null) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xCC0D1119),
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .border(1.dp, Color(0xFFDCEBFF).copy(alpha = 0.35f), CircleShape)
                        .clip(CircleShape)
                        .clickable { onSkipNext() }
                        .testTag("up_next_floating_pill"),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = null,
                            tint = Color(0xFFDCEBFF),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = formatLocalized(s.upNextPillFmt, "${nextTrack.title} • ${nextTrack.artist}"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 240.dp),
                        )
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = s.close,
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { dismissedUpNextForTrackId = track.id },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassicNowPlayingTopBar(
    albumName: String?,
    fontFamily: FontFamily,
    inkColor: Color,
    onClose: () -> Unit,
    onOpenCustomizer: () -> Unit,
    onOpenQueue: () -> Unit,
    menuExpanded: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
) {
    val s = LocalAppStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .size(48.dp)
                .testTag("now_playing_close"),
        ) {
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = s.closePlayerCd,
                tint = inkColor,
                modifier = Modifier.size(30.dp),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
        ) {
            Text(
                text = s.nowPlayingBadge,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = fontFamily,
                color = inkColor.copy(alpha = 0.68f),
                letterSpacing = 1.sp,
            )
            if (!albumName.isNullOrBlank()) {
                Text(
                    text = albumName,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = fontFamily,
                    color = inkColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onOpenCustomizer,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("now_playing_customize_button"),
            ) {
                Icon(Icons.Filled.Tune, contentDescription = s.customizePlayerCd, tint = inkColor)
            }
            IconButton(
                onClick = { onMenuExpandedChange(!menuExpanded) },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("now_playing_more_menu"),
            ) {
                Icon(Icons.Filled.MoreHoriz, contentDescription = s.moreMenuCd, tint = inkColor)
            }
        }
    }
}

@Composable
private fun NowPlayingOptionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    track: Track,
    isDownloaded: Boolean,
    onDownloadTrack: (Track) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onShareLink: () -> Unit,
    onOpenShareLyricCard: () -> Unit,
    onOpenShareSongCard: () -> Unit = onOpenShareLyricCard,
    onViewArtist: (Track) -> Unit,
    onViewAlbum: (Track) -> Unit,
    onOpenCustomizer: () -> Unit,
    onOpenLyricsSettings: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenAudioEffects: () -> Unit,
    onOpenDrivingMode: () -> Unit,
    onToggleAbLoop: () -> Unit,
    onOpenLockScreenMode: () -> Unit,
    onOpenLyricVideoStudio: () -> Unit = {},
) {
    val s = LocalAppStrings.current
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (!track.isLocal) {
            DropdownMenuItem(
                text = { Text(if (isDownloaded) s.deleteDownload else s.download) },
                leadingIcon = {
                    Icon(if (isDownloaded) Icons.Filled.DeleteOutline else Icons.Filled.Download, contentDescription = null)
                },
                onClick = {
                    onDismiss()
                    if (isDownloaded) onDeleteDownload(track.id) else onDownloadTrack(track)
                },
            )
        }
        DropdownMenuItem(
            text = { Text(s.addToPlaylist) },
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null) },
            onClick = { onDismiss(); onAddToPlaylist(track) },
        )
        DropdownMenuItem(
            text = { Text(s.playNext) },
            leadingIcon = { Icon(Icons.Filled.QueuePlayNext, contentDescription = null) },
            onClick = { onDismiss(); onPlayNext(track) },
        )
        DropdownMenuItem(
            text = { Text(s.shareSongCard) },
            leadingIcon = { Icon(Icons.Filled.Smartphone, contentDescription = null) },
            onClick = { onDismiss(); onOpenShareSongCard() },
        )
        DropdownMenuItem(
            text = { Text(s.shareSongLink) },
            leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
            onClick = { onDismiss(); onShareLink() },
        )
        DropdownMenuItem(
            text = { Text(s.shareLyricCard) },
            leadingIcon = { Icon(Icons.Filled.Lyrics, contentDescription = null) },
            onClick = { onDismiss(); onOpenShareLyricCard() },
        )
        DropdownMenuItem(
            text = { Text(s.videoStudioTitle) },
            leadingIcon = { Icon(Icons.Filled.Videocam, contentDescription = null) },
            onClick = { onDismiss(); onOpenLyricVideoStudio() },
        )
        DropdownMenuItem(
            text = { Text(s.audioEffectsTitle) },
            leadingIcon = { Icon(Icons.Filled.Speed, contentDescription = null) },
            onClick = { onDismiss(); onOpenAudioEffects() },
        )
        DropdownMenuItem(
            text = { Text(s.abLoopTitle) },
            leadingIcon = { Icon(Icons.Filled.Repeat, contentDescription = null) },
            onClick = { onDismiss(); onToggleAbLoop() },
        )
        DropdownMenuItem(
            text = { Text(s.drivingModeTitle) },
            leadingIcon = { Icon(Icons.Filled.DirectionsCar, contentDescription = null) },
            onClick = { onDismiss(); onOpenDrivingMode() },
        )
        DropdownMenuItem(
            text = { Text(s.openLockScreenModeAction) },
            leadingIcon = { Icon(Icons.Filled.LockOpen, contentDescription = null) },
            onClick = { onDismiss(); onOpenLockScreenMode() },
        )
        if (!track.isLocal) {
            DropdownMenuItem(
                text = { Text(s.viewArtist) },
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                onClick = { onDismiss(); onViewArtist(track) },
            )
            DropdownMenuItem(
                text = { Text(s.viewAlbum) },
                leadingIcon = { Icon(Icons.Filled.Album, contentDescription = null) },
                onClick = { onDismiss(); onViewAlbum(track) },
            )
        }
        DropdownMenuItem(
            text = { Text(s.customizePlayerTitle) },
            leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null) },
            onClick = { onDismiss(); onOpenCustomizer() },
        )
        DropdownMenuItem(
            text = { Text(s.settingsCategoryLyrics) },
            leadingIcon = { Icon(Icons.Filled.Lyrics, contentDescription = null) },
            onClick = { onDismiss(); onOpenLyricsSettings() },
        )
        DropdownMenuItem(
            text = { Text(s.sleepTimerTitle) },
            leadingIcon = { Icon(Icons.Filled.Bedtime, contentDescription = null) },
            onClick = { onDismiss(); onOpenSleepTimer() },
        )
        DropdownMenuItem(
            text = { Text(s.equalizerTitle) },
            leadingIcon = { Icon(Icons.Filled.Equalizer, contentDescription = null) },
            onClick = { onDismiss(); onOpenEqualizer() },
        )
    }
}

@Composable
private fun NowPlayingStatusPillsRow(
    playerState: PlayerUiState,
    inkColor: Color,
    onOpenAudioEffects: () -> Unit,
    onToggleAbLoop: () -> Unit,
) {
    val s = LocalAppStrings.current
    val hasEffect = playerState.playbackSpeed != 1.0f ||
        playerState.playbackPitch != 1.0f ||
        playerState.reverbEnabled ||
        playerState.spatial8dEnabled
    val hasAb = playerState.abLoopStartMs != null
    if (!hasEffect && !hasAb) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasEffect) {
            Surface(
                shape = CircleShape,
                color = inkColor.copy(alpha = 0.12f),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onOpenAudioEffects),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Filled.Speed, contentDescription = null, tint = inkColor, modifier = Modifier.size(13.dp))
                    Text(
                        text = "${s.effectPresetLabel(playerState.effectPreset)} • ${playerState.playbackSpeed}x",
                        style = MaterialTheme.typography.labelSmall,
                        color = inkColor,
                    )
                }
            }
        }
        if (hasAb) {
            val abLabel = if (playerState.abLoopEndMs != null) {
                "A-B ${formatMillis(playerState.abLoopStartMs!!)}–${formatMillis(playerState.abLoopEndMs!!)}"
            } else {
                "A: ${formatMillis(playerState.abLoopStartMs!!)} → B?"
            }
            Surface(
                shape = CircleShape,
                color = inkColor.copy(alpha = 0.14f),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onToggleAbLoop),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Filled.Repeat, contentDescription = null, tint = inkColor, modifier = Modifier.size(13.dp))
                    Text(
                        text = abLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = inkColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun LandscapeNowPlayingBody(
    track: Track,
    playerState: PlayerUiState,
    lyricsState: LyricsState,
    nowPlayingConfig: NowPlayingConfig,
    spectrumBands: List<Float>,
    moments: List<SongMoment>,
    reactiveCoverGlow: Float,
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    isFavorite: Boolean,
    blurTintColor: Color,
    onToggleFavorite: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val infoPane: @Composable (Modifier) -> Unit = { paneModifier ->
        LandscapeSongInfoPane(
            track = track,
            playerState = playerState,
            nowPlayingConfig = nowPlayingConfig,
            spectrumBands = spectrumBands,
            moments = moments,
            reactiveCoverGlow = reactiveCoverGlow,
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            isFavorite = isFavorite,
            onToggleFavorite = onToggleFavorite,
            onSeekTo = onSeekTo,
            onToggleShuffle = onToggleShuffle,
            onSkipPrevious = onSkipPrevious,
            onTogglePlayPause = onTogglePlayPause,
            onSkipNext = onSkipNext,
            onCycleRepeat = onCycleRepeat,
            modifier = paneModifier,
        )
    }

    val lyricsPane: @Composable (Modifier) -> Unit = { paneModifier ->
        Surface(
            modifier = paneModifier
                .fillMaxHeight()
                .testTag("now_playing_landscape_lyrics"),
            shape = RoundedCornerShape(24.dp),
            color = Color.White.copy(alpha = 0.07f),
        ) {
            SyncedLyricsPanel(
                lyricsState = lyricsState,
                fontFamily = fontFamily,
                fontWeight = fontWeight,
                bottomBlurEnabled = nowPlayingConfig.bottomBlurEnabled,
                blurTintColor = blurTintColor,
                onSeekTo = onSeekTo,
                compactMode = true,
                bottomInsetPadding = 28.dp,
                isLightBackdrop = false,
                lyricTextScale = nowPlayingConfig.lyricTextScale,
                renderEngine = nowPlayingConfig.lyricsRenderEngine,
                playbackPositionMs = playerState.positionMs,
                lyricsSyncOffsetMs = nowPlayingConfig.lyricsSyncOffsetMs,
                isPlaying = playerState.isPlaying,
                playbackSpeed = playerState.playbackSpeed,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    Row(
        modifier = modifier.testTag("now_playing_landscape_layout"),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (nowPlayingConfig.landscapeLyricsSide == LandscapeLyricsSide.LEFT) {
            lyricsPane(Modifier.weight(0.54f))
            infoPane(Modifier.weight(0.46f))
        } else {
            infoPane(Modifier.weight(0.46f))
            lyricsPane(Modifier.weight(0.54f))
        }
    }
}

@Composable
private fun LandscapeSongInfoPane(
    track: Track,
    playerState: PlayerUiState,
    nowPlayingConfig: NowPlayingConfig,
    spectrumBands: List<Float>,
    moments: List<SongMoment>,
    reactiveCoverGlow: Float,
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val mainScale = nowPlayingConfig.mainTextScale.coerceIn(0.8f, 1.35f)

    Column(
        modifier = modifier
            .fillMaxHeight()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = true),
            contentAlignment = Alignment.Center,
        ) {
            val availableHeight = maxHeight
            val compactLandscape = availableHeight < 170.dp
            if (compactLandscape) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (nowPlayingConfig.nowPlayingCoverStyle == NowPlayingCoverStyle.VINYL_DISC) {
                        VinylDiscCoverArt(
                            track = track,
                            isPlaying = playerState.isPlaying,
                            accentColor = Color(0xFFDCEBFF),
                            reactiveGlow = reactiveCoverGlow,
                            modifier = Modifier
                                .size(availableHeight.coerceIn(84.dp, 140.dp))
                                .aspectRatio(1f),
                        )
                    } else {
                        TrackCoverCard(
                            track = track,
                            cornerRadius = 18.dp,
                            iconSize = 40.dp,
                            reactiveGlow = reactiveCoverGlow,
                            modifier = Modifier
                                .size(availableHeight.coerceIn(84.dp, 140.dp))
                                .aspectRatio(1f),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            fontSize = (18f * mainScale).sp,
                            fontFamily = fontFamily,
                            fontWeight = fontWeight,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = track.artist,
                            fontSize = (14f * mainScale).sp,
                            fontFamily = fontFamily,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onToggleFavorite, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = if (isFavorite) s.removeFromFavoritesCd else s.likeSongCd,
                            tint = if (isFavorite) Color(0xFFFF4D6D) else Color.White,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val coverSize = (availableHeight - 66.dp).coerceIn(96.dp, 240.dp)
                    if (nowPlayingConfig.nowPlayingCoverStyle == NowPlayingCoverStyle.VINYL_DISC) {
                        VinylDiscCoverArt(
                            track = track,
                            isPlaying = playerState.isPlaying,
                            accentColor = Color(0xFFDCEBFF),
                            reactiveGlow = reactiveCoverGlow,
                            modifier = Modifier.size(coverSize),
                        )
                    } else {
                        TrackCoverCard(
                            track = track,
                            cornerRadius = 22.dp,
                            iconSize = 52.dp,
                            reactiveGlow = reactiveCoverGlow,
                            modifier = Modifier.size(coverSize),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                fontSize = (18f * mainScale).sp,
                                fontFamily = fontFamily,
                                fontWeight = fontWeight,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = track.artist,
                                fontSize = (14f * mainScale).sp,
                                fontFamily = fontFamily,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(48.dp)) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = if (isFavorite) s.removeFromFavoritesCd else s.likeSongCd,
                                tint = if (isFavorite) Color(0xFFFF4D6D) else Color.White,
                            )
                        }
                    }
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            val dur = playerState.durationMs.coerceAtLeast(1L)
            val pos = playerState.positionMs.coerceIn(0L, dur)
            StyledPlayerSeekBar(
                style = nowPlayingConfig.seekBarStyle,
                positionMs = pos,
                durationMs = dur,
                isPlaying = playerState.isPlaying,
                spectrumBands = spectrumBands,
                onSeekTo = onSeekTo,
                barHeight = 28.dp,
                moments = moments,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    formatMillis(pos),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = fontFamily,
                    color = Color.White.copy(alpha = 0.75f),
                )
                Text(
                    formatRemainingMillis(pos, dur),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = fontFamily,
                    color = Color.White.copy(alpha = 0.75f),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            MinimalTransportRow(
                playerState = playerState,
                inkColor = Color.White,
                accentColor = Color(0xFF7CB4FF),
                onToggleShuffle = onToggleShuffle,
                onSkipPrevious = onSkipPrevious,
                onTogglePlayPause = onTogglePlayPause,
                onSkipNext = onSkipNext,
                onCycleRepeat = onCycleRepeat,
            )
        }
    }
}

@Composable
private fun TrackCoverCard(
    track: Track,
    cornerRadius: Dp,
    iconSize: Dp,
    accentColor: Color = Color(0xFF8AB8FF),
    reactiveGlow: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val coverUrl = remember(track.thumbnailUrl) { highResArtworkUrl(track.thumbnailUrl, size = 1080) }
    val glowAlpha = (0.16f + reactiveGlow * 0.48f).coerceIn(0.14f, 0.70f)
    Box(
        modifier = modifier
            .shadow(22.dp, RoundedCornerShape(cornerRadius), spotColor = accentColor.copy(alpha = glowAlpha))
            .clip(RoundedCornerShape(cornerRadius))
            .background(Color.White.copy(alpha = 0.08f))
            .border(
                width = (1f + reactiveGlow * 1.4f).dp,
                color = if (reactiveGlow > 0.12f) accentColor.copy(alpha = glowAlpha) else Color.White.copy(alpha = 0.16f),
                shape = RoundedCornerShape(cornerRadius),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (coverUrl.isNotBlank()) {
            AsyncImage(
                model = coverUrl,
                contentDescription = track.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                Icons.Filled.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
private fun VinylDiscCoverArt(
    track: Track,
    isPlaying: Boolean,
    accentColor: Color,
    reactiveGlow: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val coverUrl = remember(track.thumbnailUrl) { highResArtworkUrl(track.thumbnailUrl, size = 1080) }
    var rotationDeg by remember(track.id) { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying, track.id) {
        if (!isPlaying) return@LaunchedEffect
        var lastNs = 0L
        while (true) {
            androidx.compose.runtime.withFrameNanos { frameNs ->
                if (lastNs != 0L) {
                    val deltaSec = ((frameNs - lastNs).coerceAtLeast(0L) / 1_000_000_000f).coerceAtMost(0.1f)
                    rotationDeg = (rotationDeg + deltaSec * 28f) % 360f
                }
                lastNs = frameNs
            }
        }
    }
    val toneArmAngle by animateFloatAsState(
        targetValue = if (isPlaying) 24f else 4f,
        animationSpec = tween(durationMillis = 550),
        label = "vinyl_tonearm",
    )

    Box(
        modifier = modifier.testTag("vinyl_disc_cover"),
        contentAlignment = Alignment.Center,
    ) {
        // Rotating vinyl platter + artwork center label
        Box(
            modifier = Modifier
                .fillMaxSize(0.92f)
                .graphicsLayer { rotationZ = rotationDeg }
                .shadow(24.dp, CircleShape, spotColor = accentColor.copy(alpha = (0.25f + reactiveGlow * 0.5f).coerceIn(0f, 0.85f)))
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            Color(0xFF1D222D),
                            Color(0xFF0A0D12),
                            Color(0xFF141923),
                            Color(0xFF06080B),
                        ),
                    ),
                )
                .border(
                    width = (1.5f + reactiveGlow * 1.6f).dp,
                    color = accentColor.copy(alpha = (0.25f + reactiveGlow * 0.55f).coerceIn(0.25f, 0.85f)),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val rMax = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)
                for (step in 1..14) {
                    val r = rMax * (0.42f + step * 0.039f)
                    drawCircle(
                        color = Color.White.copy(alpha = if (step % 3 == 0) 0.11f else 0.05f),
                        radius = r,
                        center = center,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.12f to Color(0xFFDCEBFF).copy(alpha = 0.22f),
                        0.26f to Color.Transparent,
                        0.60f to Color(0xFFDCEBFF).copy(alpha = 0.16f),
                        0.78f to Color.Transparent,
                        1.0f to Color.Transparent,
                    ),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = rMax * 0.45f),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize(0.46f)
                    .clip(CircleShape)
                    .border(2.5.dp, accentColor.copy(alpha = 0.65f), CircleShape)
                    .background(Color(0xFF161B26)),
                contentAlignment = Alignment.Center,
            ) {
                if (coverUrl.isNotBlank()) {
                    AsyncImage(
                        model = coverUrl,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        Icons.Filled.MusicNote,
                        contentDescription = null,
                        tint = Color(0xFFDCEBFF),
                        modifier = Modifier.size(34.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF07090E))
                        .border(1.5.dp, Color(0xFFDCEBFF).copy(alpha = 0.7f), CircleShape),
                )
            }
        }

        // Sleek platinum tonearm overlay at top-right
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pivot = Offset(size.width * 0.87f, size.height * 0.12f)
            rotate(degrees = toneArmAngle, pivot = pivot) {
                val armEnd = Offset(pivot.x - size.width * 0.08f, pivot.y + size.height * 0.44f)
                drawLine(
                    color = Color(0xFFDCEBFF).copy(alpha = 0.88f),
                    start = pivot,
                    end = armEnd,
                    strokeWidth = 3.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawRoundRect(
                    color = Color(0xFFB6D2FF),
                    topLeft = Offset(armEnd.x - 6.dp.toPx(), armEnd.y - 2.dp.toPx()),
                    size = Size(12.dp.toPx(), 18.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                )
            }
            drawCircle(
                color = Color(0xFF1B2230),
                radius = 12.dp.toPx(),
                center = pivot,
            )
            drawCircle(
                color = Color(0xFFDCEBFF),
                radius = 6.dp.toPx(),
                center = pivot,
            )
        }
    }
}

@Suppress("DEPRECATION")
private fun triggerBassHapticPulse(context: Context, intensity: Float) {
    runCatching {
        val amp = (intensity * 115f).toInt().coerceIn(28, 125)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator?.vibrate(VibrationEffect.createOneShot(14L, amp))
        } else {
            val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(14L, amp))
            } else {
                vib.vibrate(14L)
            }
        }
    }
}
