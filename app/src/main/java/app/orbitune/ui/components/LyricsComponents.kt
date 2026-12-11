package app.orbitune.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as ComposeRepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import app.orbitune.data.model.LyricLineUi
import app.orbitune.data.model.LyricsRenderEngine
import app.orbitune.data.model.LyricsState
import app.orbitune.data.model.RepeatMode
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import app.orbitune.lyrics.OrbiTuneLyricsParser
import app.orbitune.playback.PlayerUiState
import app.orbitune.ui.theme.SilverBlueGlow
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

fun isLightBackdropColor(color: Color): Boolean =
    ColorUtils.calculateLuminance(color.toArgb()) > 0.42

fun formatRemainingMillis(positionMs: Long, durationMs: Long): String {
    val rem = (durationMs - positionMs).coerceAtLeast(0L)
    return "-${formatMillis(rem)}"
}

/**
 * Pure vector OrbiTune dual-crescent + center-orb logo mark used for instrumental break
 * fills and subtle badges. Fills smoothly bottom-to-top according to [fillFraction].
 */
@Composable
fun OrbiTuneInstrumentalLogoMark(
    fillFraction: Float,
    tint: Color,
    isAnimating: Boolean,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "orbitune_break_logo")
    val slowSpin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7200, easing = LinearEasing),
            repeatMode = ComposeRepeatMode.Restart,
        ),
        label = "break_spin",
    )
    val orbPulse by transition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
            repeatMode = ComposeRepeatMode.Reverse,
        ),
        label = "break_orb_pulse",
    )

    val effectiveSpin = if (isAnimating) slowSpin else 0f
    val effectivePulse = if (isAnimating) orbPulse else 1f
    val smoothFill by animateFloatAsState(
        targetValue = fillFraction.coerceIn(0.08f, 1f),
        animationSpec = tween(durationMillis = 160, easing = LinearEasing),
        label = "break_fill",
    )

    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val rOrb = s * 0.15f
        val rInner = s * 0.25f
        val rOuter = s * 0.46f

        val wingPath = Path().apply {
            moveTo(cx, cy - rOuter)
            arcTo(
                rect = Rect(cx - rOuter, cy - rOuter, cx + rOuter, cy + rOuter),
                startAngleDegrees = 270f,
                sweepAngleDegrees = -145f,
                forceMoveTo = false,
            )
            lineTo(cx, cy + rInner)
            arcTo(
                rect = Rect(cx - rInner, cy - rInner, cx + rInner, cy + rInner),
                startAngleDegrees = 90f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false,
            )
            close()
        }

        fun drawOrbiLogo(alpha: Float) {
            val fillBrush = Brush.linearGradient(
                colors = listOf(tint.copy(alpha = alpha), SilverBlueGlow.copy(alpha = alpha * 0.85f)),
                start = Offset(0f, 0f),
                end = Offset(this.size.width, this.size.height),
            )
            rotate(degrees = effectiveSpin, pivot = Offset(cx, cy)) {
                drawPath(path = wingPath, brush = fillBrush)
                rotate(degrees = 180f, pivot = Offset(cx, cy)) {
                    drawPath(path = wingPath, brush = fillBrush)
                }
            }
            scale(scale = effectivePulse, pivot = Offset(cx, cy)) {
                drawCircle(
                    color = tint.copy(alpha = alpha),
                    radius = rOrb,
                    center = Offset(cx, cy),
                )
            }
        }

        // Subtle base silhouette
        drawOrbiLogo(alpha = 0.24f)

        // Progressive bottom-to-top active fill
        val clipTop = this.size.height * (1f - smoothFill)
        clipRect(left = 0f, top = clipTop, right = this.size.width, bottom = this.size.height) {
            drawOrbiLogo(alpha = 0.96f)
        }
    }
}

/**
 * Animated OrbiTune instrumental interlude logo centered cleanly inside the lyrics list
 * while vocals are paused in a silent break. Disappears smoothly once vocals start.
 */
@Composable
private fun OrbiTuneInstrumentalBreakRow(
    line: LyricLineUi,
    isActive: Boolean,
    isPlaying: Boolean,
    currentPosMs: Long,
    primaryInk: Color,
    compactMode: Boolean,
    onClick: () -> Unit,
) {
    val s = LocalAppStrings.current
    val duration = (line.endMs - line.startMs).coerceAtLeast(1_000L).toFloat()
    val progress = ((currentPosMs - line.startMs).toFloat() / duration).coerceIn(0f, 1f)

    AnimatedVisibility(
        visible = isActive,
        enter = fadeIn(tween(340, easing = FastOutSlowInEasing)) +
            expandVertically(tween(360, easing = FastOutSlowInEasing)) +
            scaleIn(tween(340), initialScale = 0.86f),
        exit = fadeOut(tween(240, easing = FastOutSlowInEasing)) +
            shrinkVertically(tween(260, easing = FastOutSlowInEasing)) +
            scaleOut(tween(220), targetScale = 0.88f),
        label = "orbitune_instrumental_break",
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = if (compactMode) 12.dp else 22.dp)
                .semantics { contentDescription = s.instrumentalBreakCd }
                .clickable(onClick = onClick)
                .testTag("lyrics_instrumental_orbitune_logo"),
            contentAlignment = Alignment.Center,
        ) {
            OrbiTuneInstrumentalLogoMark(
                fillFraction = progress,
                tint = primaryInk,
                isAnimating = isPlaying,
                size = if (compactMode) 56.dp else 82.dp,
            )
        }
    }
}

/**
 * Animated duet vocalist indicator pill showing active singer (Vokal 1 / Vokal 2).
 */
@Composable
private fun LyricsSingerCuePill(
    label: String,
    alignment: Int,
    primaryInk: Color,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val bias by animateFloatAsState(
        targetValue = when (alignment) {
            1 -> 1f
            2 -> 0f
            else -> -1f
        },
        animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
        label = "singer_cue_bias",
    )
    val horizontalBiasAlignment = remember(bias) {
        androidx.compose.ui.BiasAlignment(horizontalBias = bias, verticalBias = 0f)
    }

    val transition = rememberInfiniteTransition(label = "singer_cue_bars")
    val b1 by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420), ComposeRepeatMode.Reverse),
        label = "sb1",
    )
    val b2 by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(560), ComposeRepeatMode.Reverse),
        label = "sb2",
    )
    val b3 by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(380), ComposeRepeatMode.Reverse),
        label = "sb3",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 4.dp),
        contentAlignment = horizontalBiasAlignment,
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(primaryInk.copy(alpha = 0.12f))
                .border(1.dp, primaryInk.copy(alpha = 0.20f), CircleShape)
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Canvas(modifier = Modifier.size(11.dp)) {
                val barW = 2.4.dp.toPx()
                val gap = (size.width - barW * 3) / 2f
                val fracs = if (isPlaying) listOf(b1, b2, b3) else listOf(0.45f, 0.75f, 0.55f)
                fracs.forEachIndexed { i, f ->
                    val h = size.height * f
                    drawRoundRect(
                        color = primaryInk.copy(alpha = 0.9f),
                        topLeft = Offset(i * (barW + gap), (size.height - h) / 2f),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                    )
                }
            }
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = primaryInk.copy(alpha = 0.92f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Minimalist 1-line synced lyric preview used in Now Playing portrait.
 * Shows OrbiTune vector mark smoothly during instrumental gaps and disappears when vocals return.
 */
@Composable
fun SingleLineSyncedLyricText(
    lyricsState: LyricsState,
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    isLightBackdrop: Boolean = false,
    lyricTextScale: Float = 1.0f,
    playbackPositionMs: Long = 0L,
    lyricsSyncOffsetMs: Long = 0L,
    isPlaying: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val activeLine = lyricsState.lines.getOrNull(lyricsState.activeLineIndex)
    val lineKey = activeLine?.let { "${lyricsState.activeLineIndex}_${it.startMs}_${it.isInstrumental}" }
        ?: if (lyricsState.isLoading) "loading" else "empty"

    val inkPrimary = if (isLightBackdrop) Color(0xFF14161B) else Color.White
    val inkMuted = if (isLightBackdrop) Color(0xFF14161B).copy(alpha = 0.45f) else Color(0xFF9EA5B3)
    val activeGlow = Shadow(
        color = if (isLightBackdrop) Color.Black.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.65f),
        offset = Offset.Zero,
        blurRadius = if (isLightBackdrop) 8f else 14f,
    )
    val fontSizeSp = (16f * lyricTextScale.coerceIn(0.8f, 1.35f)).sp
    val adjustedPosMs = (playbackPositionMs + lyricsSyncOffsetMs).coerceAtLeast(0L)

    AnimatedContent(
        targetState = lineKey,
        transitionSpec = {
            (fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 3 }) togetherWith
                (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 3 })
        },
        modifier = modifier,
        label = "single_line_lyric_anim",
    ) { _ ->
        when {
            lyricsState.isLoading -> {
                Text(
                    text = s.loadingSyncedLyrics,
                    fontFamily = fontFamily,
                    fontWeight = fontWeight,
                    fontSize = (14f * lyricTextScale).sp,
                    color = inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            activeLine != null && activeLine.isInstrumental -> {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    OrbiTuneInstrumentalLogoMark(
                        fillFraction = 0.88f,
                        tint = inkPrimary,
                        isAnimating = isPlaying,
                        size = 24.dp,
                    )
                }
            }

            activeLine != null -> {
                SweptDynamicLyricText(
                    line = activeLine,
                    isActive = true,
                    isPlaying = isPlaying,
                    adjustedPosMs = adjustedPosMs,
                    primaryInk = inkPrimary,
                    mutedInk = inkMuted,
                    textStyle = TextStyle(
                        fontFamily = fontFamily,
                        fontWeight = fontWeight,
                        fontSize = fontSizeSp,
                    ),
                    activeShadow = activeGlow,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    featherDp = 10f,
                )
            }

            lyricsState.lines.any { !it.isInstrumental && it.text.isNotBlank() } -> {
                val firstVocal = lyricsState.lines.first { !it.isInstrumental && it.text.isNotBlank() }
                Text(
                    text = firstVocal.text,
                    fontFamily = fontFamily,
                    fontWeight = fontWeight,
                    fontSize = fontSizeSp,
                    color = inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            else -> {
                Text(
                    text = if (lyricsState.plainFallback != null) s.tapFullLyrics else s.lyricsLabel,
                    fontFamily = fontFamily,
                    fontWeight = fontWeight,
                    fontSize = (14f * lyricTextScale).sp,
                    color = inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Multi-engine synced lyrics panel powered by OrbiTune rendering styles:
 * - CLASSIC: Smooth line/word fade + spring scale
 * - V2_WORD_BY_WORD: Expressive per-word sweep gradient fill + distance fade/blur + duet alignment
 * - ENHANCED_GLOW: Spotlight glow halo behind active lyric + sweeping word aura
 * - Centered OrbiTune instrumental break logo mark that automatically hides once vocals resume
 */
@Composable
fun SyncedLyricsPanel(
    lyricsState: LyricsState,
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    bottomBlurEnabled: Boolean,
    blurTintColor: Color,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
    compactMode: Boolean = false,
    bottomInsetPadding: Dp = 36.dp,
    isLightBackdrop: Boolean = false,
    lyricTextScale: Float = 1.0f,
    renderEngine: LyricsRenderEngine = LyricsRenderEngine.V2_WORD_BY_WORD,
    playbackPositionMs: Long = 0L,
    lyricsSyncOffsetMs: Long = 0L,
    isPlaying: Boolean = true,
    onOpenManualSearch: (() -> Unit)? = null,
    onSurfaceTap: (() -> Unit)? = null,
) {
    val s = LocalAppStrings.current
    val listState = rememberLazyListState()
    var userPausedAutoScroll by remember { mutableStateOf(false) }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            userPausedAutoScroll = true
        } else if (userPausedAutoScroll) {
            delay(3200L)
            userPausedAutoScroll = false
        }
    }

    LaunchedEffect(lyricsState.activeLineIndex, lyricsState.lines.size, userPausedAutoScroll) {
        if (userPausedAutoScroll) return@LaunchedEffect
        val idx = lyricsState.activeLineIndex
        if (idx >= 0 && idx < lyricsState.lines.size) {
            listState.animateScrollToItem(
                index = (idx - 1).coerceAtLeast(0),
                scrollOffset = if (idx > 0) 24 else 0,
            )
        }
    }

    val adjustedPosMs = (playbackPositionMs + lyricsSyncOffsetMs).coerceAtLeast(0L)
    val showsDuet = remember(lyricsState.lines) {
        lyricsState.lines
            .filterNot { it.isInstrumental }
            .map { it.alignment }
            .distinct()
            .size > 1
    }

    val fadeEdgeModifier = if (bottomBlurEnabled) {
        Modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.07f to Color.Black,
                        0.82f to Color.Black,
                        1.0f to Color.Transparent,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
    } else {
        Modifier
    }

    val scaleClamped = lyricTextScale.coerceIn(0.75f, 1.45f)
    val baseFontSize = (if (compactMode) 21.5f else 29.0f) * scaleClamped
    val primaryInk = if (isLightBackdrop) Color(0xFF14161B) else Color.White
    val inactiveInk = if (isLightBackdrop) Color(0xFF14161B).copy(alpha = 0.38f) else Color.White.copy(alpha = 0.40f)

    val activeLine = lyricsState.lines.getOrNull(lyricsState.activeLineIndex)
    val activeSingerRaw = activeLine
        ?.takeIf { !it.isInstrumental && showsDuet && it.singers.isNotEmpty() }
        ?.singers
        ?.firstOrNull()
    val singerDisplayLabel = remember(activeSingerRaw, s) {
        activeSingerRaw?.let { raw ->
            val clean = when (raw.lowercase()) {
                "v1" -> "1"
                "v2" -> "2"
                "v1000" -> "1 & 2"
                else -> raw
            }
            formatLocalized(s.singerVocalFmt, clean)
        }
    }

    Box(
        modifier = modifier.then(
            if (onSurfaceTap != null) {
                Modifier.pointerInput(Unit) {
                    detectTapGestures(onTap = { onSurfaceTap() })
                }
            } else {
                Modifier
            },
        ),
    ) {
        when {
            lyricsState.isLoading || lyricsState.isSearchingManual -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    OrbiTuneLogoLoader(
                        size = if (compactMode) 48.dp else 64.dp,
                        label = s.fetchingSyncedLyrics,
                        tint = primaryInk,
                    )
                }
            }

            lyricsState.lines.isNotEmpty() -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    AnimatedVisibility(
                        visible = !compactMode && singerDisplayLabel != null,
                        enter = fadeIn(tween(240)) + scaleIn(tween(240), initialScale = 0.88f),
                        exit = fadeOut(tween(200)) + scaleOut(tween(200), targetScale = 0.92f),
                    ) {
                        singerDisplayLabel?.let { label ->
                            LyricsSingerCuePill(
                                label = label,
                                alignment = activeLine?.alignment ?: 0,
                                primaryInk = primaryInk,
                                isPlaying = isPlaying,
                            )
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .then(fadeEdgeModifier),
                        contentPadding = PaddingValues(
                            start = if (compactMode) 14.dp else 26.dp,
                            end = if (compactMode) 14.dp else 26.dp,
                            top = if (compactMode) 16.dp else 24.dp,
                            bottom = bottomInsetPadding + 32.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(if (compactMode) 16.dp else 26.dp),
                    ) {
                        itemsIndexed(lyricsState.lines, key = { idx, line -> "ly_${idx}_${line.startMs}_${line.isInstrumental}" }) { idx, line ->
                            val isActive = idx == lyricsState.activeLineIndex
                            val lineAlign = when {
                                !showsDuet -> Alignment.Start
                                line.alignment == 1 -> Alignment.End
                                line.alignment == 2 -> Alignment.CenterHorizontally
                                else -> Alignment.Start
                            }
                            if (line.isInstrumental) {
                                OrbiTuneInstrumentalBreakRow(
                                    line = line,
                                    isActive = isActive,
                                    isPlaying = isPlaying,
                                    currentPosMs = adjustedPosMs,
                                    primaryInk = primaryInk,
                                    compactMode = compactMode,
                                    onClick = { onSeekTo(line.startMs) },
                                )
                            } else {
                                val dist = if (lyricsState.activeLineIndex >= 0) {
                                    abs(idx - lyricsState.activeLineIndex)
                                } else {
                                    1
                                }
                                SyncedLyricLineItem(
                                    line = line,
                                    isActive = isActive,
                                    isPlaying = isPlaying,
                                    distanceFromActive = dist,
                                    activeWordIndex = if (isActive) lyricsState.activeWordIndex else -1,
                                    adjustedPosMs = adjustedPosMs,
                                    renderEngine = renderEngine,
                                    fontFamily = fontFamily,
                                    fontWeight = fontWeight,
                                    baseFontSizeSp = baseFontSize,
                                    primaryInk = primaryInk,
                                    inactiveInk = inactiveInk,
                                    isLightBackdrop = isLightBackdrop,
                                    horizontalAlignment = lineAlign,
                                    onClick = {
                                        userPausedAutoScroll = false
                                        onSeekTo(line.startMs)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            !lyricsState.plainFallback.isNullOrBlank() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(fadeEdgeModifier)
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = if (compactMode) 14.dp else 26.dp,
                            end = if (compactMode) 14.dp else 26.dp,
                            top = 20.dp,
                            bottom = bottomInsetPadding + 32.dp,
                        ),
                ) {
                    Text(
                        text = lyricsState.plainFallback,
                        fontFamily = fontFamily,
                        fontWeight = fontWeight,
                        fontSize = baseFontSize.sp,
                        lineHeight = (baseFontSize * 1.42f).sp,
                        color = primaryInk.copy(alpha = 0.88f),
                    )
                }
            }

            else -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(horizontal = 24.dp),
                    ) {
                        Text(
                            text = lyricsState.manualSearchError ?: s.lyricsUnavailable,
                            fontFamily = fontFamily,
                            fontWeight = fontWeight,
                            fontSize = 16.sp,
                            color = inactiveInk,
                            textAlign = TextAlign.Center,
                        )
                        if (onOpenManualSearch != null) {
                            FilledTonalButton(
                                onClick = onOpenManualSearch,
                                shape = CircleShape,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = primaryInk.copy(alpha = 0.14f),
                                    contentColor = primaryInk,
                                ),
                                modifier = Modifier.testTag("lyrics_empty_search_button"),
                            ) {
                                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(s.searchLyricsAction)
                            }
                        }
                    }
                }
            }
        }

        if (bottomBlurEnabled) {
            BottomFrostedBlurOverlay(
                tintColor = blurTintColor,
                height = if (compactMode) 48.dp else 68.dp,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun SyncedLyricLineItem(
    line: LyricLineUi,
    isActive: Boolean,
    isPlaying: Boolean,
    distanceFromActive: Int,
    activeWordIndex: Int,
    adjustedPosMs: Long,
    renderEngine: LyricsRenderEngine,
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    baseFontSizeSp: Float,
    primaryInk: Color,
    inactiveInk: Color,
    isLightBackdrop: Boolean,
    horizontalAlignment: Alignment.Horizontal,
    onClick: () -> Unit,
) {
    val targetScale = when (renderEngine) {
        LyricsRenderEngine.CLASSIC -> if (isActive) 1.07f else 0.975f
        LyricsRenderEngine.V2_WORD_BY_WORD -> if (isActive) 1.09f else 0.965f
        LyricsRenderEngine.ENHANCED_GLOW -> if (isActive) 1.11f else 0.955f
    }
    val activeScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(
            dampingRatio = if (renderEngine == LyricsRenderEngine.ENHANCED_GLOW) 0.78f else 0.85f,
            stiffness = Spring.StiffnessLow,
        ),
        label = "lyric_gpu_scale",
    )

    val depthAlphaTarget = when {
        isActive -> 1f
        renderEngine == LyricsRenderEngine.CLASSIC -> 1f
        distanceFromActive <= 1 -> 0.85f
        distanceFromActive == 2 -> 0.68f
        else -> 0.50f
    }
    val depthAlpha by animateFloatAsState(
        targetValue = depthAlphaTarget,
        animationSpec = tween(durationMillis = 280),
        label = "lyric_depth_alpha",
    )

    val glowRadius = when (renderEngine) {
        LyricsRenderEngine.CLASSIC -> if (isLightBackdrop) 8f else 14f
        LyricsRenderEngine.V2_WORD_BY_WORD -> if (isLightBackdrop) 10f else 18f
        LyricsRenderEngine.ENHANCED_GLOW -> if (isLightBackdrop) 14f else 26f
    }
    val glowAlpha = when (renderEngine) {
        LyricsRenderEngine.CLASSIC -> if (isLightBackdrop) 0.14f else 0.62f
        LyricsRenderEngine.V2_WORD_BY_WORD -> if (isLightBackdrop) 0.18f else 0.72f
        LyricsRenderEngine.ENHANCED_GLOW -> if (isLightBackdrop) 0.24f else 0.92f
    }
    val glowShadow = remember(isLightBackdrop, renderEngine) {
        Shadow(
            color = if (isLightBackdrop) Color.Black.copy(alpha = glowAlpha) else Color.White.copy(alpha = glowAlpha),
            offset = Offset.Zero,
            blurRadius = glowRadius,
        )
    }

    val blurModifier = if (
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        !isActive &&
        renderEngine != LyricsRenderEngine.CLASSIC &&
        distanceFromActive >= 3
    ) {
        Modifier.blur(((distanceFromActive - 2).coerceAtMost(3) * 1.1f).dp)
    } else {
        Modifier
    }

    val originX = when (horizontalAlignment) {
        Alignment.End -> 1f
        Alignment.CenterHorizontally -> 0.5f
        else -> 0f
    }
    val textAlign = when (horizontalAlignment) {
        Alignment.End -> TextAlign.End
        Alignment.CenterHorizontally -> TextAlign.Center
        else -> TextAlign.Start
    }
    val lineHeightSp: TextUnit = (baseFontSizeSp * 1.28f).sp
    val activeFontWeight = remember(fontWeight) {
        FontWeight((fontWeight.weight + 150).coerceIn(700, 900))
    }

    val enhancedPillBg = if (isActive && renderEngine == LyricsRenderEngine.ENHANCED_GLOW) {
        primaryInk.copy(alpha = if (isLightBackdrop) 0.08f else 0.11f)
    } else {
        Color.Transparent
    }

    Column(
        horizontalAlignment = horizontalAlignment,
        modifier = Modifier
            .fillMaxWidth()
            .then(blurModifier)
            .graphicsLayer {
                scaleX = activeScale
                scaleY = activeScale
                alpha = depthAlpha
                transformOrigin = TransformOrigin(originX, 0.5f)
            }
            .clip(RoundedCornerShape(14.dp))
            .background(enhancedPillBg)
            .clickable(onClick = onClick)
            .padding(
                vertical = if (renderEngine == LyricsRenderEngine.ENHANCED_GLOW && isActive) 8.dp else 4.dp,
                horizontal = if (renderEngine == LyricsRenderEngine.ENHANCED_GLOW && isActive) 10.dp else 2.dp,
            ),
    ) {
        SweptDynamicLyricText(
            line = line,
            isActive = isActive,
            isPlaying = isPlaying,
            adjustedPosMs = adjustedPosMs,
            primaryInk = primaryInk,
            mutedInk = inactiveInk,
            textStyle = TextStyle(
                fontFamily = fontFamily,
                fontWeight = if (isActive) activeFontWeight else FontWeight.SemiBold,
                fontSize = baseFontSizeSp.sp,
                lineHeight = lineHeightSp,
                textAlign = textAlign,
            ),
            activeShadow = glowShadow,
            featherDp = if (renderEngine == LyricsRenderEngine.CLASSIC) 4f else 14f,
            modifier = Modifier.fillMaxWidth(),
        )

        if (!line.romanizedText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = line.romanizedText,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = (baseFontSizeSp * 0.62f).sp,
                lineHeight = (baseFontSizeSp * 0.80f).sp,
                color = if (isActive) primaryInk.copy(alpha = 0.68f) else inactiveInk.copy(alpha = 0.85f),
                textAlign = textAlign,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (!line.translatedText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = line.translatedText,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = (baseFontSizeSp * 0.66f).sp,
                lineHeight = (baseFontSizeSp * 0.86f).sp,
                color = if (isActive) primaryInk.copy(alpha = 0.72f) else inactiveInk.copy(alpha = 0.82f),
                textAlign = textAlign,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Aesthetic bottom frosted blur / atmospheric haze layer.
 */
@Composable
fun BottomFrostedBlurOverlay(
    tintColor: Color,
    height: Dp = 68.dp,
    modifier: Modifier = Modifier,
) {
    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(20.dp)
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(blurModifier)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            tintColor.copy(alpha = 0.45f),
                            tintColor.copy(alpha = 0.86f),
                        ),
                    ),
                ),
        )
    }
}

/**
 * Minimalist Apple Music-style Transport Row:
 * Clean crisp icons (Shuffle, FastRewind, Pause/Play, FastForward, Repeat/RepeatOne).
 */
@Composable
fun MinimalTransportRow(
    playerState: PlayerUiState,
    inkColor: Color,
    accentColor: Color,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onToggleShuffle,
            modifier = Modifier
                .size(48.dp)
                .testTag("now_playing_shuffle"),
        ) {
            Icon(
                imageVector = Icons.Filled.Shuffle,
                contentDescription = s.shuffle,
                tint = if (playerState.shuffleEnabled) inkColor else inkColor.copy(alpha = 0.42f),
                modifier = Modifier.size(22.dp),
            )
        }

        IconButton(
            onClick = onSkipPrevious,
            modifier = Modifier
                .size(54.dp)
                .testTag("now_playing_prev"),
        ) {
            Icon(
                imageVector = Icons.Filled.FastRewind,
                contentDescription = s.previous,
                tint = inkColor,
                modifier = Modifier.size(36.dp),
            )
        }

        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(CircleShape)
                .clickable(onClick = onTogglePlayPause)
                .testTag("now_playing_play_pause"),
            contentAlignment = Alignment.Center,
        ) {
            if (playerState.isBuffering) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    strokeWidth = 3.dp,
                    color = inkColor,
                )
            } else {
                Icon(
                    imageVector = if (playerState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (playerState.isPlaying) s.pause else s.play,
                    tint = inkColor,
                    modifier = Modifier.size(44.dp),
                )
            }
        }

        IconButton(
            onClick = onSkipNext,
            modifier = Modifier
                .size(54.dp)
                .testTag("now_playing_next"),
        ) {
            Icon(
                imageVector = Icons.Filled.FastForward,
                contentDescription = s.next,
                tint = inkColor,
                modifier = Modifier.size(36.dp),
            )
        }

        IconButton(
            onClick = onCycleRepeat,
            modifier = Modifier
                .size(48.dp)
                .testTag("now_playing_repeat"),
        ) {
            Icon(
                imageVector = if (playerState.repeatMode == RepeatMode.ONE) {
                    Icons.Filled.RepeatOne
                } else {
                    Icons.Filled.Repeat
                },
                contentDescription = s.repeat,
                tint = if (playerState.repeatMode != RepeatMode.OFF) inkColor else inkColor.copy(alpha = 0.42f),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/**
 * Interactive hardware STREAM_MUSIC Volume slider + Bluetooth / output route badge.
 */
@Composable
fun PlayerVolumeBar(
    inkColor: Color,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val s = LocalAppStrings.current
    val audioManager = remember {
        runCatching { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()
    }

    fun readVolumeFraction(): Float {
        if (audioManager == null) return 0.5f
        return runCatching {
            val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
            cur.toFloat() / max.toFloat()
        }.getOrDefault(0.5f)
    }

    fun hasExternalBluetoothOrHeadset(): Boolean {
        if (audioManager == null) return false
        return runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { dev ->
                dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                    dev.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    dev.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    dev.type == AudioDeviceInfo.TYPE_USB_HEADSET
            }
        }.getOrDefault(false)
    }

    var volumeFraction by remember { mutableFloatStateOf(readVolumeFraction()) }
    var isBluetoothOrHeadset by remember { mutableStateOf(hasExternalBluetoothOrHeadset()) }
    var barWidthPx by remember { mutableFloatStateOf(1f) }
    var dragging by remember { mutableStateOf(false) }

    DisposableEffect(audioManager) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (!dragging) {
                    volumeFraction = readVolumeFraction()
                }
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter("android.media.VOLUME_CHANGED_ACTION"),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }

        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                isBluetoothOrHeadset = hasExternalBluetoothOrHeadset()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                isBluetoothOrHeadset = hasExternalBluetoothOrHeadset()
            }
        }
        runCatching { audioManager?.registerAudioDeviceCallback(callback, null) }

        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
            runCatching { audioManager?.unregisterAudioDeviceCallback(callback) }
        }
    }

    fun applyVolumeFraction(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        volumeFraction = clamped
        if (audioManager != null) {
            runCatching {
                val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                val target = (clamped * max).roundToInt().coerceIn(0, max)
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
            }
        }
    }

    val animatedVol by animateFloatAsState(
        targetValue = volumeFraction,
        animationSpec = tween(durationMillis = if (dragging) 0 else 120),
        label = "volume_fraction",
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.VolumeDown,
            contentDescription = s.volumeCd,
            tint = inkColor.copy(alpha = 0.58f),
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(24.dp)
                .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        applyVolumeFraction(offset.x / barWidthPx)
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            applyVolumeFraction(offset.x / barWidthPx)
                        },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            applyVolumeFraction(change.position.x / barWidthPx)
                        },
                    )
                },
        ) {
            val h = 4.dp.toPx()
            val y = (size.height - h) / 2f
            val r = h / 2f
            drawRoundRect(
                color = inkColor.copy(alpha = 0.22f),
                topLeft = Offset(0f, y),
                size = Size(size.width, h),
                cornerRadius = CornerRadius(r, r),
            )
            val fillW = (size.width * animatedVol).coerceIn(0f, size.width)
            drawRoundRect(
                color = inkColor.copy(alpha = 0.84f),
                topLeft = Offset(0f, y),
                size = Size(fillW, h),
                cornerRadius = CornerRadius(r, r),
            )
            drawCircle(
                color = inkColor,
                radius = 5.5.dp.toPx(),
                center = Offset(fillW.coerceIn(5.5.dp.toPx(), size.width - 5.5.dp.toPx()), size.height / 2f),
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
            contentDescription = s.volumeCd,
            tint = inkColor.copy(alpha = 0.58f),
            modifier = Modifier.size(18.dp),
        )
        if (isBluetoothOrHeadset) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Filled.Bluetooth,
                contentDescription = s.bluetoothAudio,
                tint = inkColor.copy(alpha = 0.72f),
                modifier = Modifier.size(16.dp),
            )
        } else {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Filled.Headphones,
                contentDescription = s.deviceSpeaker,
                tint = inkColor.copy(alpha = 0.42f),
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

/**
 * 4-Icon Minimalist Bottom Action Bar:
 * Lyrics (with active pill when active) • Queue • Share • Sleep Timer
 */
@Composable
fun PlayerBottomActionBar(
    inkColor: Color,
    isLyricsActive: Boolean,
    sleepTimerActive: Boolean,
    onToggleLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenShare: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (isLyricsActive) inkColor.copy(alpha = 0.14f) else Color.Transparent)
                .clickable(onClick = onToggleLyrics)
                .testTag(if (isLyricsActive) "full_lyrics_close" else "now_playing_lyrics_button"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Lyrics,
                contentDescription = if (isLyricsActive) s.closeLyricsCd else s.openFullLyricsCd,
                tint = if (isLyricsActive) inkColor else inkColor.copy(alpha = 0.62f),
                modifier = Modifier.size(22.dp),
            )
        }

        IconButton(
            onClick = onOpenQueue,
            modifier = Modifier
                .size(48.dp)
                .testTag("now_playing_queue_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                contentDescription = s.openQueueCd,
                tint = inkColor.copy(alpha = 0.65f),
                modifier = Modifier.size(22.dp),
            )
        }

        IconButton(
            onClick = onOpenShare,
            modifier = Modifier
                .size(48.dp)
                .testTag("now_playing_share_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.Share,
                contentDescription = s.share,
                tint = inkColor.copy(alpha = 0.65f),
                modifier = Modifier.size(21.dp),
            )
        }

        IconButton(
            onClick = onOpenSleepTimer,
            modifier = Modifier
                .size(48.dp)
                .testTag("now_playing_sleep_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.Bedtime,
                contentDescription = s.sleepTimerTitle,
                tint = if (sleepTimerActive) inkColor else inkColor.copy(alpha = 0.65f),
                modifier = Modifier.size(21.dp),
            )
        }
    }
}
