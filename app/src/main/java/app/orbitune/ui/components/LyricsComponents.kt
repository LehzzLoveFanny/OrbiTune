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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as ComposeRepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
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
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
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
import app.orbitune.lyrics.OrbiTuneChords
import app.orbitune.lyrics.OrbiTuneLyricsParser
import app.orbitune.playback.PlayerUiState
import app.orbitune.ui.theme.SilverBlueGlow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    playbackSpeed: Float = 1.0f,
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
                    featherDp = 12f,
                    playbackSpeed = playbackSpeed,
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

private data class LyricRowDepth(
    val alpha: Float,
    val scale: Float,
    val blurDp: Float,
)

private class LyricRowDepthMotion(start: LyricRowDepth) {
    val alpha = Animatable(start.alpha)
    val scale = Animatable(start.scale)
    val blurDp = Animatable(start.blurDp)
    private var last = start

    suspend fun follow(target: LyricRowDepth, snap: Boolean) {
        if (target == last) return
        last = target
        if (snap) {
            alpha.snapTo(target.alpha)
            scale.snapTo(target.scale)
            blurDp.snapTo(target.blurDp)
            return
        }
        coroutineScope {
            launch { alpha.animateTo(target.alpha, tween(320)) }
            launch { scale.animateTo(target.scale, spring(dampingRatio = 1f, stiffness = 300f)) }
            launch { blurDp.animateTo(target.blurDp, tween(420)) }
        }
    }
}

/**
 * Multi-engine synced lyrics panel featuring:
 * - Critically damped scroll glide (`OMEGA = 9f`) with trailing 20 ms-per-row wave stagger
 * - Depth blur (`RenderEffect.BlurEffect` on Android 12+), smooth opacity/scale depth, and tap squeeze
 * - Allocation-free `DstOut` karaoke sweep (`SweepPainter`), RTL/Indic whole-word transitions,
 *   and held-syllable per-letter wobble/nudge/wave animations
 * - Centered OrbiTune instrumental break mark that breathes and hides cleanly when vocals return
 * - Staggered cascade entrance animation for unsynced plain lyrics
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
    playbackSpeed: Float = 1.0f,
    onOpenManualSearch: (() -> Unit)? = null,
    onSurfaceTap: (() -> Unit)? = null,
    chordModeEnabled: Boolean = false,
    chordTransposeSemitones: Int = 0,
    chordSongSeed: String = "",
    selectionMode: Boolean = false,
    selectedLineIndices: Set<Int> = emptySet(),
    onToggleLineSelection: ((Int) -> Unit)? = null,
    onEnterSelectionWithLine: ((Int) -> Unit)? = null,
) {
    val context = LocalContext.current
    val s = LocalAppStrings.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val canBlur = remember(context) { OrbiTuneLyricsDeviceCapabilities.canBlurLyrics(context) }
    val animationsEnabled = remember(context) { OrbiTuneLyricsDeviceCapabilities.animationsEnabled(context) }

    val glide = remember(lyricsState.trackId, lyricsState.lines.size) { OrbiTuneScrollGlide() }
    var browsing by remember(lyricsState.trackId, lyricsState.lines.size) { mutableStateOf(false) }
    var touching by remember { mutableStateOf(false) }
    var lastTouchNs by remember { mutableLongStateOf(0L) }
    var viewportHeight by remember { mutableIntStateOf(0) }
    var rowTops by remember(lyricsState.trackId, lyricsState.lines.size) {
        mutableStateOf(IntArray(lyricsState.lines.size))
    }
    var rowHeights by remember(lyricsState.trackId, lyricsState.lines.size) {
        mutableStateOf(IntArray(lyricsState.lines.size))
    }
    var layoutVersion by remember { mutableIntStateOf(0) }
    var scrollDirection by remember { mutableIntStateOf(1) }
    var prevAnchorIdx by remember(lyricsState.trackId, lyricsState.lines.size) { mutableIntStateOf(-1) }
    var snapDepthUntilNs by remember(lyricsState.trackId, lyricsState.lines.size) {
        mutableLongStateOf(System.nanoTime() + 400_000_000L)
    }

    val ticker = rememberOrbiTuneLyricsTicker(
        positionMs = playbackPositionMs,
        isPlaying = isPlaying,
        playbackSpeed = playbackSpeed,
        offsetMs = lyricsSyncOffsetMs,
        busy = { glide.moving(System.nanoTime()) },
        trackKey = lyricsState.trackId to lyricsState.lines.size,
    )

    val lineLeadMs = if (!lyricsState.hasWordTimings) 250L else 0L
    val anchorLineIndex by remember(lyricsState.lines, lineLeadMs) {
        derivedStateOf {
            if (lyricsState.lines.isEmpty()) -1
            else OrbiTuneLyricsParser.findActiveLineIndex(lyricsState.lines, ticker.time + lineLeadMs)
        }
    }
    val highlightLineIndex by remember(lyricsState.lines) {
        derivedStateOf {
            if (lyricsState.lines.isEmpty()) -1
            else OrbiTuneLyricsParser.findActiveLineIndex(lyricsState.lines, ticker.time)
        }
    }

    LaunchedEffect(anchorLineIndex) {
        if (anchorLineIndex >= 0 && prevAnchorIdx >= 0 && anchorLineIndex != prevAnchorIdx) {
            scrollDirection = if (anchorLineIndex >= prevAnchorIdx) 1 else -1
        }
        if (anchorLineIndex >= 0) prevAnchorIdx = anchorLineIndex
    }

    val topPaddingPx = with(density) { (if (compactMode) 18.dp else 28.dp).toPx() }
    val bottomPaddingPx = with(density) { (bottomInsetPadding + 36.dp).toPx() }
    val limitTopPx = with(density) { (if (compactMode) 56.dp else 96.dp).toPx() }
    val limitBottomPx = with(density) { (if (compactMode) 88.dp else 148.dp).toPx() }
    val wavePx = with(density) { 68.dp.toPx() }
    val rowGapPx = with(density) { (if (compactMode) 14.dp else 22.dp).roundToPx() }
    val blurUnitPx = with(density) { 0.8.dp.toPx() }
    val blurCache = remember { HashMap<Int, RenderEffect>() }

    fun blurEffectFor(dpVal: Float): RenderEffect? {
        if (!canBlur || renderEngine == LyricsRenderEngine.CLASSIC) return null
        val px = dpVal * (blurUnitPx / 0.8f)
        if (px < 0.4f) return null
        val step = (px * 2f).roundToInt()
        if (step <= 0) return null
        return blurCache.getOrPut(step) { BlurEffect(step / 2f, step / 2f, TileMode.Decal) }
    }

    fun targetScrollFor(idx: Int): Float {
        if (rowTops.isEmpty() || viewportHeight <= 0) return 0f
        val safeIdx = idx.coerceIn(0, rowTops.lastIndex)
        val anchorFraction = if (compactMode) 0.25f else 0.31f
        return (rowTops[safeIdx] - viewportHeight * anchorFraction)
    }

    fun minScrollLimit(): Float {
        val rawMax = ((rowTops.lastOrNull() ?: 0) + (rowHeights.lastOrNull() ?: 0) - limitTopPx)
        return ((rowTops.firstOrNull() ?: 0) - viewportHeight + limitBottomPx).coerceAtMost(rawMax)
    }

    fun maxScrollLimit(): Float {
        val rawMax = ((rowTops.lastOrNull() ?: 0) + (rowHeights.lastOrNull() ?: 0) - limitTopPx)
        return rawMax.coerceAtLeast(minScrollLimit())
    }

    fun waveDelayNs(index: Int): Long {
        if (!animationsEnabled || rowTops.isEmpty()) return 0L
        val a = anchorLineIndex.coerceIn(0, rowTops.lastIndex)
        val dist = (rowTops.getOrElse(index) { 0 } - rowTops.getOrElse(a) { 0 }).toFloat()
        val behind = if (scrollDirection >= 0) dist > 0f else dist < 0f
        if (!behind) return 0L
        val ms = (abs(dist) / wavePx * 20f).coerceAtMost(200f)
        return (ms * 1_000_000L).toLong()
    }

    // Critically damped follow glide whenever anchor line or layout updates
    LaunchedEffect(lyricsState.trackId, lyricsState.lines.size) {
        var first = true
        var lastSeeks = ticker.seeks
        snapshotFlow { Triple(anchorLineIndex, layoutVersion, ticker.seeks) }.collect { (anchor, _, seeks) ->
            if (viewportHeight <= 0 || lyricsState.lines.isEmpty()) return@collect
            val now = ticker.nowNanos
            val targetIdx = if (anchor >= 0) anchor else 0
            val target = targetScrollFor(targetIdx).coerceIn(minScrollLimit(), maxScrollLimit())
            if (first) {
                glide.snapTo(target, now)
                first = false
            } else if (seeks != lastSeeks) {
                browsing = false
                if (animationsEnabled) glide.glideTo(target, now) else glide.snapTo(target, now)
            } else if (!browsing) {
                if (animationsEnabled) glide.glideTo(target, now) else glide.snapTo(target, now)
            }
            lastSeeks = seeks
            ticker.frame = now
        }
    }

    // Resume following 8s after user finishes browsing
    LaunchedEffect(lastTouchNs, browsing) {
        if (!browsing || lyricsState.lines.isEmpty()) return@LaunchedEffect
        delay(8_000L)
        if (!touching) {
            browsing = false
            val targetIdx = anchorLineIndex.coerceAtLeast(0)
            val target = targetScrollFor(targetIdx).coerceIn(minScrollLimit(), maxScrollLimit())
            glide.glideTo(target, ticker.nowNanos)
            ticker.frame = ticker.nowNanos
        }
    }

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
                        0.10f to Color.Black,
                        0.85f to Color.Black,
                        1.0f to Color.Transparent,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
    } else {
        Modifier
    }

    val scaleClamped = lyricTextScale.coerceIn(0.75f, 1.45f)
    val baseFontSize = (if (compactMode) 22.0f else 31.0f) * scaleClamped
    val primaryInk = if (isLightBackdrop) Color(0xFF14161B) else Color.White
    val inactiveInk = if (isLightBackdrop) Color(0xFF14161B).copy(alpha = 0.40f) else Color.White.copy(alpha = 0.42f)

    val activeLine = lyricsState.lines.getOrNull(highlightLineIndex)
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
                        size = if (compactMode) 56.dp else 84.dp,
                        label = null,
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

                    val dragState = rememberDraggableState { delta ->
                        val now = ticker.nowNanos
                        val cur = glide.valueAt(now)
                        browsing = true
                        glide.setManual((cur - delta).coerceIn(minScrollLimit(), maxScrollLimit()), now)
                        ticker.frame = System.nanoTime()
                    }

                    val sidePad = if (compactMode) 14.dp else 24.dp

                    Layout(
                        content = {
                            lyricsState.lines.forEachIndexed { idx, line ->
                                key("ly_${idx}_${line.startMs}_${line.isInstrumental}") {
                                    val isActive by remember(idx) {
                                        derivedStateOf { idx == highlightLineIndex }
                                    }
                                    val depthTarget by remember(idx, browsing, renderEngine) {
                                        derivedStateOf {
                                            if (highlightLineIndex < 0) {
                                                LyricRowDepth(alpha = 0.72f, scale = 0.97f, blurDp = 0f)
                                            } else if (isActive) {
                                                val sTarget = when (renderEngine) {
                                                    LyricsRenderEngine.CLASSIC -> 1.02f
                                                    LyricsRenderEngine.V2_WORD_BY_WORD -> 1.045f
                                                    LyricsRenderEngine.ENHANCED_GLOW -> 1.06f
                                                }
                                                LyricRowDepth(alpha = 1f, scale = sTarget, blurDp = 0f)
                                            } else if (browsing) {
                                                LyricRowDepth(alpha = 0.64f, scale = 0.95f, blurDp = 0f)
                                            } else {
                                                val dist = abs(idx - highlightLineIndex).coerceAtMost(5)
                                                val a = maxOf(0.56f - 0.09f * maxOf(dist, 1), 0.18f)
                                                val b = if (dist in 1..4 && renderEngine != LyricsRenderEngine.CLASSIC) 0.8f * dist else 0f
                                                LyricRowDepth(alpha = a, scale = 0.94f, blurDp = b)
                                            }
                                        }
                                    }
                                    val depth = remember(idx) { LyricRowDepthMotion(depthTarget) }
                                    LaunchedEffect(depth, depthTarget) {
                                        val snap = !animationsEnabled || System.nanoTime() < snapDepthUntilNs
                                        depth.follow(depthTarget, snap)
                                    }

                                    val squeeze = remember { Animatable(1f) }
                                    val lineAlign = when {
                                        !showsDuet -> Alignment.Start
                                        line.alignment == 1 -> Alignment.End
                                        line.alignment == 2 -> Alignment.CenterHorizontally
                                        else -> Alignment.Start
                                    }
                                    val originX = when (lineAlign) {
                                        Alignment.End -> 1f
                                        Alignment.CenterHorizontally -> 0.5f
                                        else -> 0f
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = sidePad)
                                            .graphicsLayer {
                                                val now = ticker.frame
                                                val scroll = glide.valueAt(now - waveDelayNs(idx))
                                                translationY = -scroll
                                                alpha = depth.alpha.value
                                                val sVal = depth.scale.value * squeeze.value
                                                scaleX = sVal
                                                scaleY = sVal
                                                renderEffect = blurEffectFor(depth.blurDp.value)
                                                transformOrigin = TransformOrigin(originX, 0.5f)
                                            },
                                    ) {
                                        if (line.isInstrumental) {
                                            OrbiTuneInstrumentalBreakRow(
                                                line = line,
                                                isActive = isActive,
                                                isPlaying = isPlaying,
                                                currentPosMs = ticker.time,
                                                primaryInk = primaryInk,
                                                compactMode = compactMode,
                                                onClick = {
                                                    browsing = false
                                                    onSeekTo(line.startMs)
                                                },
                                            )
                                        } else {
                                            val rowChords = if (chordModeEnabled) {
                                                remember(line.text, idx, chordSongSeed, chordTransposeSemitones) {
                                                    OrbiTuneChords.lineChordsFor(
                                                        lineText = line.text,
                                                        lineIndex = idx,
                                                        songSeed = chordSongSeed,
                                                        transposeSemitones = chordTransposeSemitones,
                                                    )
                                                }
                                            } else {
                                                emptyList()
                                            }
                                            SyncedLyricLineItem(
                                                line = line,
                                                isActive = isActive,
                                                isPlaying = isPlaying,
                                                adjustedPosMs = ticker.time,
                                                playbackSpeed = playbackSpeed,
                                                renderEngine = renderEngine,
                                                fontFamily = fontFamily,
                                                fontWeight = fontWeight,
                                                baseFontSizeSp = baseFontSize,
                                                primaryInk = primaryInk,
                                                inactiveInk = inactiveInk,
                                                isLightBackdrop = isLightBackdrop,
                                                horizontalAlignment = lineAlign,
                                                chords = rowChords,
                                                selectionMode = selectionMode,
                                                isSelected = idx in selectedLineIndices,
                                                onPressState = { pressed ->
                                                    scope.launch {
                                                        squeeze.animateTo(if (pressed) 0.985f else 1f, tween(120))
                                                    }
                                                },
                                                onClick = {
                                                    if (selectionMode && onToggleLineSelection != null) {
                                                        onToggleLineSelection(idx)
                                                    } else {
                                                        browsing = false
                                                        onSeekTo(line.startMs)
                                                    }
                                                },
                                                onLongPress = if (onEnterSelectionWithLine != null) {
                                                    { onEnterSelectionWithLine(idx) }
                                                } else {
                                                    null
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clipToBounds()
                            .then(fadeEdgeModifier)
                            .draggable(
                                state = dragState,
                                orientation = Orientation.Vertical,
                                onDragStarted = {
                                    touching = true
                                    lastTouchNs = System.nanoTime()
                                },
                                onDragStopped = { velocity ->
                                    touching = false
                                    scope.launch {
                                        val startV = glide.valueAt(ticker.nowNanos)
                                        AnimationState(startV, -velocity).animateDecay(
                                            exponentialDecay(frictionMultiplier = 1.8f),
                                        ) {
                                            val clamped = value.coerceIn(minScrollLimit(), maxScrollLimit())
                                            glide.setManual(clamped, System.nanoTime())
                                            ticker.frame = System.nanoTime()
                                            if (clamped != value) cancelAnimation()
                                        }
                                        lastTouchNs = System.nanoTime()
                                    }
                                },
                            ),
                    ) { measurables, constraints ->
                        val w = constraints.maxWidth
                        val h = if (constraints.hasBoundedHeight) constraints.maxHeight else 2000
                        val placeables = measurables.map {
                            it.measure(Constraints(minWidth = w, maxWidth = w))
                        }
                        val tops = IntArray(placeables.size)
                        val heights = IntArray(placeables.size)
                        var y = topPaddingPx.roundToInt()
                        for (i in placeables.indices) {
                            tops[i] = y
                            heights[i] = placeables[i].height
                            val gapAfter = if (i < placeables.lastIndex && heights[i] > 0) rowGapPx else 0
                            y += placeables[i].height + gapAfter
                        }
                        val changed = viewportHeight != h || !rowTops.contentEquals(tops) || !rowHeights.contentEquals(heights)
                        if (changed) {
                            rowTops = tops
                            rowHeights = heights
                            viewportHeight = h
                            layoutVersion++
                        }
                        layout(w, h) {
                            placeables.forEachIndexed { i, p ->
                                p.place(0, tops[i])
                            }
                        }
                    }
                }
            }

            !lyricsState.plainFallback.isNullOrBlank() -> {
                UnsyncedWaveLyricsBody(
                    rawText = lyricsState.plainFallback,
                    fontFamily = fontFamily,
                    fontWeight = fontWeight,
                    baseFontSizeSp = baseFontSize,
                    primaryInk = primaryInk,
                    animationsEnabled = animationsEnabled,
                    canBlur = canBlur && renderEngine != LyricsRenderEngine.CLASSIC,
                    compactMode = compactMode,
                    bottomInsetPadding = bottomInsetPadding,
                    fadeEdgeModifier = fadeEdgeModifier,
                )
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

/**
 * Animated OrbiTune instrumental interlude logo centered cleanly inside the lyrics flow
 * while vocals are paused in a silent break. Smoothly unfolds and collapses as vocals return.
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
        enter = fadeIn(tween(320, easing = FastOutSlowInEasing)) +
            expandVertically(tween(340, easing = FastOutSlowInEasing)) +
            scaleIn(tween(320), initialScale = 0.85f),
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

@Composable
private fun UnsyncedWaveLyricsBody(
    rawText: String,
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    baseFontSizeSp: Float,
    primaryInk: Color,
    animationsEnabled: Boolean,
    canBlur: Boolean,
    compactMode: Boolean,
    bottomInsetPadding: Dp,
    fadeEdgeModifier: Modifier,
) {
    val lines = remember(rawText) { rawText.lines() }
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val glide = remember(rawText) { OrbiTuneScrollGlide() }
    val appearStartNs = remember(rawText) { System.nanoTime() }
    var frameNs by remember(rawText) { mutableLongStateOf(System.nanoTime()) }

    LaunchedEffect(rawText, animationsEnabled) {
        if (!animationsEnabled) return@LaunchedEffect
        val endNs = appearStartNs + 1_300_000_000L
        while (System.nanoTime() < endNs) {
            androidx.compose.runtime.withFrameNanos { frameNs = it }
        }
    }

    var viewportHeight by remember { mutableIntStateOf(0) }
    var totalHeight by remember { mutableIntStateOf(0) }
    var rowTops by remember(rawText) { mutableStateOf(IntArray(lines.size)) }
    var rowHeights by remember(rawText) { mutableStateOf(IntArray(lines.size)) }

    val topPadPx = with(density) { (if (compactMode) 18.dp else 26.dp).roundToPx() }
    val bottomPadPx = with(density) { (bottomInsetPadding + 36.dp).roundToPx() }
    val gapPx = with(density) { (if (compactMode) 10.dp else 14.dp).roundToPx() }
    val risePx = with(density) { 18.dp.toPx() }
    val blurUnitPx = with(density) { 0.8.dp.toPx() }
    val blurCache = remember { HashMap<Int, RenderEffect>() }

    fun maxScroll(): Float = (totalHeight - viewportHeight).coerceAtLeast(0).toFloat()

    val dragState = rememberDraggableState { delta ->
        val cur = glide.valueAt(System.nanoTime())
        glide.setManual((cur - delta).coerceIn(0f, maxScroll()), System.nanoTime())
        frameNs = System.nanoTime()
    }

    val sidePad = if (compactMode) 14.dp else 24.dp

    Layout(
        content = {
            lines.forEachIndexed { idx, lineText ->
                val display = lineText.ifBlank { " " }
                Text(
                    text = display,
                    fontFamily = fontFamily,
                    fontWeight = fontWeight,
                    fontSize = (baseFontSizeSp * 0.90f).sp,
                    lineHeight = (baseFontSizeSp * 1.24f).sp,
                    color = primaryInk.copy(alpha = 0.92f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = sidePad)
                        .graphicsLayer {
                            val now = frameNs
                            val scroll = glide.valueAt(now)
                            val share = if (!animationsEnabled) {
                                1f
                            } else {
                                val t = ((now - appearStartNs) / 1_000_000f - 40f * minOf(idx, 14)) / 450f
                                val p = t.coerceIn(0f, 1f)
                                1f - (1f - p) * (1f - p) * (1f - p)
                            }
                            translationY = -scroll + (1f - share) * risePx
                            val center = viewportHeight / 2f
                            val mid = (rowTops.getOrElse(idx) { 0 } + rowHeights.getOrElse(idx) { 0 } / 2f) - scroll
                            val distFrac = if (viewportHeight > 0) abs(mid - center) / viewportHeight else 0f
                            val step = when {
                                distFrac < 0.28f -> 0
                                distFrac < 0.40f -> 1
                                else -> 2
                            }
                            alpha = (if (step == 0) 0.96f else if (step == 1) 0.78f else 0.58f) * share
                            val blurDp = if (step == 0) 0f else if (step == 1) 0.7f else 1.4f
                            val blurStep = ((blurDp * (blurUnitPx / 0.8f)) * 2f).roundToInt()
                            renderEffect = if (canBlur && blurStep > 0) {
                                blurCache.getOrPut(blurStep) {
                                    BlurEffect(blurStep / 2f, blurStep / 2f, TileMode.Decal)
                                }
                            } else {
                                null
                            }
                        },
                )
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .then(fadeEdgeModifier)
            .draggable(
                state = dragState,
                orientation = Orientation.Vertical,
                onDragStopped = { velocity ->
                    scope.launch {
                        val startV = glide.valueAt(System.nanoTime())
                        AnimationState(startV, -velocity).animateDecay(
                            exponentialDecay(frictionMultiplier = 1.8f),
                        ) {
                            val clamped = value.coerceIn(0f, maxScroll())
                            glide.setManual(clamped, System.nanoTime())
                            frameNs = System.nanoTime()
                            if (clamped != value) cancelAnimation()
                        }
                    }
                },
            ),
    ) { measurables, constraints ->
        val w = constraints.maxWidth
        val h = if (constraints.hasBoundedHeight) constraints.maxHeight else 2000
        val placeables = measurables.map { it.measure(Constraints(minWidth = w, maxWidth = w)) }
        val tops = IntArray(placeables.size)
        val heights = IntArray(placeables.size)
        var y = topPadPx
        for (i in placeables.indices) {
            tops[i] = y
            heights[i] = placeables[i].height
            y += placeables[i].height + gapPx
        }
        rowTops = tops
        rowHeights = heights
        viewportHeight = h
        totalHeight = y + bottomPadPx
        layout(w, h) {
            placeables.forEachIndexed { i, p ->
                p.place(0, tops[i])
            }
        }
    }
}

@Composable
private fun SyncedLyricLineItem(
    line: LyricLineUi,
    isActive: Boolean,
    isPlaying: Boolean,
    adjustedPosMs: Long,
    playbackSpeed: Float,
    renderEngine: LyricsRenderEngine,
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    baseFontSizeSp: Float,
    primaryInk: Color,
    inactiveInk: Color,
    isLightBackdrop: Boolean,
    horizontalAlignment: Alignment.Horizontal,
    chords: List<String> = emptyList(),
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    onPressState: (Boolean) -> Unit,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)? = null,
) {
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

    val textAlign = when (horizontalAlignment) {
        Alignment.End -> TextAlign.End
        Alignment.CenterHorizontally -> TextAlign.Center
        else -> TextAlign.Start
    }
    val lineHeightSp: TextUnit = (baseFontSizeSp * 1.26f).sp
    val activeFontWeight = remember(fontWeight) {
        FontWeight((fontWeight.weight + 150).coerceIn(700, 900))
    }

    val enhancedPillBg = when {
        isSelected -> SilverBlueGlow.copy(alpha = if (isLightBackdrop) 0.24f else 0.22f)
        isActive && renderEngine == LyricsRenderEngine.ENHANCED_GLOW ->
            primaryInk.copy(alpha = if (isLightBackdrop) 0.08f else 0.11f)
        else -> Color.Transparent
    }

    Column(
        horizontalAlignment = horizontalAlignment,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(enhancedPillBg)
            .then(
                if (isSelected) {
                    Modifier.border(1.dp, SilverBlueGlow.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                } else {
                    Modifier
                },
            )
            .pointerInput(line.startMs, selectionMode) {
                detectTapGestures(
                    onPress = {
                        onPressState(true)
                        tryAwaitRelease()
                        onPressState(false)
                    },
                    onTap = { onClick() },
                    onLongPress = if (onLongPress != null) {
                        { onLongPress() }
                    } else {
                        null
                    },
                )
            }
            .padding(
                vertical = if ((renderEngine == LyricsRenderEngine.ENHANCED_GLOW && isActive) || isSelected) 8.dp else 4.dp,
                horizontal = if ((renderEngine == LyricsRenderEngine.ENHANCED_GLOW && isActive) || isSelected) 10.dp else 2.dp,
            ),
    ) {
        if (chords.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 3.dp),
            ) {
                chords.forEach { chord ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(SilverBlueGlow.copy(alpha = if (isActive) 0.26f else 0.14f))
                            .border(
                                1.dp,
                                SilverBlueGlow.copy(alpha = if (isActive) 0.62f else 0.30f),
                                RoundedCornerShape(6.dp),
                            )
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = chord,
                            fontSize = (baseFontSizeSp * 0.44f).coerceIn(11f, 15f).sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isLightBackdrop) Color(0xFF1A4B8C) else Color(0xFFD6E8FF),
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selectionMode) {
                Icon(
                    imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (isSelected) SilverBlueGlow else inactiveInk,
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .size(20.dp),
                )
            }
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
                playbackSpeed = playbackSpeed,
                modifier = Modifier.weight(1f),
            )
        }

        if (!line.romanizedText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = line.romanizedText,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = (baseFontSizeSp * 0.60f).sp,
                lineHeight = (baseFontSizeSp * 0.78f).sp,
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
                fontSize = (baseFontSizeSp * 0.64f).sp,
                lineHeight = (baseFontSizeSp * 0.84f).sp,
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
