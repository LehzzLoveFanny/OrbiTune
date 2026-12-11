package app.orbitune.ui.components

import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orbitune.R
import app.orbitune.data.model.LyricsState
import app.orbitune.overlay.CoverPalette
import app.orbitune.overlay.IslandColors
import app.orbitune.overlay.IslandConfig
import app.orbitune.overlay.IslandFrame
import app.orbitune.overlay.IslandGeometry
import app.orbitune.overlay.IslandRenderer
import app.orbitune.overlay.IslandStyle
import app.orbitune.overlay.LiquidGlass
import app.orbitune.overlay.SpinClock
import app.orbitune.overlay.Spring
import app.orbitune.overlay.SystemDynamicIslandController
import app.orbitune.playback.PlayerUiState
import app.orbitune.ui.theme.LocalOrbiTuneColors
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

/**
 * Generates the signature pink/violet/cyan sample cover art when no track is playing.
 */
fun sampleIslandCover(): Bitmap {
    val b = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(b)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.shader = LinearGradient(
        0f,
        0f,
        128f,
        128f,
        intArrayOf(0xFFFF5FA2.toInt(), 0xFF8A5CFF.toInt(), 0xFF2FD3E8.toInt()),
        null,
        Shader.TileMode.CLAMP,
    )
    c.drawRect(0f, 0f, 128f, 128f, p)
    p.shader = RadialGradient(44f, 40f, 46f, 0x66FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
    c.drawCircle(44f, 40f, 46f, p)
    return b
}

@Composable
fun IslandPreviewPhoneBox(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF363F54), Color(0xFF1C2230), Color(0xFF10141A)),
                ),
            )
            .border(1.dp, Color.White.copy(alpha = 0.30f), shape),
    ) {
        content()
    }
}

/**
 * Live interactive previews powered by the exact Canvas IslandRenderer + physics + LiquidGlass
 * pipeline used by SystemDynamicIslandController:
 * 1) "On screen": pill in place under status bar; tap toggles full card morph.
 * 2) "Expanded card": full card with interactive Play/Pause, Prev/Next, Progress scrub & Lyrics page.
 */
@Composable
fun DynamicIslandOrbiTunePreviews(
    cfg: IslandConfig,
    playerState: PlayerUiState,
    lyricsState: LyricsState,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
    favoriteIds: Set<String> = emptySet(),
    onToggleFavorite: () -> Unit = {},
    spectrumBands: List<Float> = emptyList(),
) {
    val context = LocalContext.current
    val colors = LocalOrbiTuneColors.current
    val density = LocalDensity.current.density
    val screenRenderer = remember(density) { IslandRenderer(density) }
    val cardRenderer = remember(density) { IslandRenderer(density) }
    val fallbackCover = remember { sampleIslandCover() }
    val fallbackPalette = remember(fallbackCover) { CoverPalette.of(fallbackCover) }

    val realTrack = playerState.currentTrack
    var loadedCover by remember { mutableStateOf<Bitmap?>(null) }
    var loadedPalette by remember { mutableStateOf<CoverPalette?>(null) }

    LaunchedEffect(realTrack?.thumbnailUrl) {
        val url = realTrack?.thumbnailUrl
        if (url.isNullOrBlank()) {
            loadedCover = null
            loadedPalette = null
            return@LaunchedEffect
        }
        val bmp = withContext(Dispatchers.IO) {
            runCatching {
                val req = ImageRequest.Builder(context)
                    .data(url)
                    .size(160)
                    .allowHardware(false)
                    .build()
                val res = ImageLoader(context).execute(req) as? SuccessResult
                (res?.drawable as? BitmapDrawable)?.bitmap
            }.getOrNull()
        }
        loadedCover = bmp
        loadedPalette = bmp?.let {
            withContext(Dispatchers.Default) { runCatching { CoverPalette.of(it) }.getOrNull() }
        }
    }

    val activeCover = loadedCover ?: fallbackCover
    val activePalette = loadedPalette ?: fallbackPalette

    val (sw, sh) = remember(context) {
        SystemDynamicIslandController.screenSize(context).let {
            if (it.first <= 0 || it.second <= 0) 1080 to 2400 else it
        }
    }
    val status = remember(context, density) {
        SystemDynamicIslandController.statusBarHeight(context).takeIf { it > 0 } ?: (24f * density).toInt()
    }
    val dark = !colors.isLight
    val appAccent = colors.accent.toArgb()

    var open by remember { mutableStateOf(false) }
    var samplePlaying by remember { mutableStateOf(true) }
    var sampleFavorite by remember { mutableStateOf(false) }
    var samplePositionMs by remember { mutableLongStateOf(42_000L) }
    var liquidLight by remember { mutableStateOf<Boolean?>(null) }

    val morph = remember { Spring.morph() }
    val page = remember { Spring.page() }
    val since = remember { SystemClock.uptimeMillis() }
    val tick by produceState(0L) {
        while (true) withFrameMillis { value = it }
    }

    val isPlaying = if (realTrack != null) playerState.isPlaying else samplePlaying
    LaunchedEffect(isPlaying) {
        SpinClock.setPlaying(isPlaying)
    }

    LaunchedEffect(open) {
        morph.animateTo(if (open) 1f else 0f)
    }
    LaunchedEffect(open, cfg.autoClose) {
        if (open) {
            delay(((cfg.autoClose + 2f) * 1000f).toLong())
            open = false
        }
    }

    val sampleTitle = stringResource(R.string.island_sample_title)
    val sampleArtist = stringResource(R.string.island_sample_artist)
    val sampleLyric = stringResource(R.string.island_sample_lyric)

    val title = realTrack?.title ?: sampleTitle
    val artist = realTrack?.artist ?: sampleArtist
    val posMs = if (realTrack != null) playerState.positionMs.coerceAtLeast(0L) else samplePositionMs
    val durMs = if (realTrack != null) playerState.durationMs.coerceAtLeast(1L) else 200_000L

    val screenFrame = remember { IslandFrame() }
    val cardFrame = remember { IslandFrame() }
    val screenGeo = IslandGeometry(cfg, density, sw, sh, status, false)
    val cardGeo = IslandGeometry(cfg, density, sw, sh, status, false, centerX = sw / 2f, topOverride = 0f)

    LaunchedEffect(cfg, dark, activeCover) {
        if (cfg.style != IslandStyle.LIQUID) {
            screenFrame.liquidPill = null
            screenFrame.liquidCard = null
            cardFrame.liquidPill = null
            cardFrame.liquidCard = null
            liquidLight = null
            return@LaunchedEffect
        }
        delay(80L)
        val result = withContext(Dispatchers.Default) {
            runCatching { LiquidGlass.make(activeCover, screenGeo, cfg, dark) }.getOrNull()
        } ?: return@LaunchedEffect
        for (f in arrayOf(screenFrame, cardFrame)) {
            f.liquidPill = result.pill
            f.liquidCard = result.card
            f.liquidMix = 1f
        }
        liquidLight = result.light
    }

    fun fillFrame(f: IslandFrame, morphValue: Float) {
        f.morph = morphValue
        f.now = SystemClock.uptimeMillis()
        f.playing = isPlaying
        f.eqLevel = if (isPlaying) 1f else 0f
        if (spectrumBands.isNotEmpty()) {
            for (i in 0 until 5) {
                val idx = (i * 3).coerceAtMost(spectrumBands.lastIndex)
                f.bandLevels[i] = (0.20f + spectrumBands[idx] * 0.80f).coerceIn(0.18f, 1f)
            }
        }
        f.title = title
        f.artist = artist
        f.titleArtist = if (artist.isBlank()) title else "$title - $artist"
        f.marqueeFrom = since
        f.cover = activeCover
        f.colors = IslandColors.resolve(cfg, activePalette, dark, appAccent, liquidLight)
        f.positionMs = posMs
        f.durationMs = durMs
        f.hasNext = true
        f.isFavorite = if (realTrack != null) realTrack.id in favoriteIds else sampleFavorite
        f.spinDeg = SpinClock.angle()
        f.lyricPage = page.value()

        val activeIdx = lyricsState.activeLineIndex
        val lines = lyricsState.lines
        if (realTrack != null && lines.isNotEmpty()) {
            val anchor = if (activeIdx in lines.indices) activeIdx else lines.indexOfLast { it.startMs <= posMs }.coerceAtLeast(0)
            val lineText = lines.getOrNull(anchor)?.text ?: sampleLyric
            f.lyric = lineText
            f.lyricFill = lineText.length * 0.52f
            f.lyricsAvailable = true
            f.pageStatus = null
            for (k in 0 until 5) {
                f.pageLines[k] = lines.getOrNull(anchor + k - 2)?.text
            }
        } else {
            f.lyric = sampleLyric
            f.lyricFill = sampleLyric.length * 0.48f
            f.lyricsAvailable = true
            f.pageStatus = null
            f.pageLines[0] = null
            f.pageLines[1] = sampleArtist
            f.pageLines[2] = sampleLyric
            f.pageLines[3] = sampleTitle
            f.pageLines[4] = null
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.island_preview_screen),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = colors.textSecondary,
            modifier = Modifier.padding(start = 6.dp, bottom = 6.dp),
        )
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val scale = constraints.maxWidth / sw.toFloat()
            val closedH = max(screenGeo.pillWindow.bottom + 44f * density, 132f * density)
            val openH = max(closedH, screenGeo.card.bottom + 22f * density)
            val shown by animateFloatAsState(
                targetValue = if (open) openH else closedH,
                animationSpec = spring(dampingRatio = 0.92f, stiffness = 200f),
                label = "previewHeight",
            )
            var swipeAcc by remember { mutableStateOf(0f) }
            IslandPreviewPhoneBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(((shown * scale) / density).dp)
                    .pointerInput(Unit) { detectTapGestures { open = !open } }
                    .pointerInput(open) {
                        if (!open) {
                            detectHorizontalDragGestures(
                                onDragStart = { swipeAcc = 0f },
                                onHorizontalDrag = { _, dragAmount -> swipeAcc += dragAmount },
                                onDragEnd = {
                                    if (swipeAcc <= -56f) onSkipNext()
                                    else if (swipeAcc >= 56f) onSkipPrevious()
                                    swipeAcc = 0f
                                },
                                onDragCancel = { swipeAcc = 0f },
                            )
                        }
                    }
                    .testTag("dynamic_island_screen_preview"),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    tick
                    drawRect(
                        color = Color(0x2EFFFFFF),
                        topLeft = Offset(14f * density, status * scale),
                        size = Size(size.width - 28f * density, 1f * density),
                    )
                    fillFrame(screenFrame, morph.value())
                    screenFrame.holeX = screenGeo.pill.centerX()
                    drawIntoCanvas { c ->
                        val n = c.nativeCanvas
                        n.save()
                        n.scale(scale, scale)
                        screenRenderer.draw(n, screenGeo, screenFrame, 0f, 0f, cfg.opacity / 100f)
                        n.restore()
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = stringResource(R.string.island_preview_card),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = colors.textSecondary,
            modifier = Modifier.padding(start = 6.dp, bottom = 6.dp),
        )
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val room = constraints.maxWidth - 28f * density
            val s = min(1f, room / cardGeo.card.width())
            val boxH = cardGeo.card.height() * s + 40f * density
            val geoNow by rememberUpdatedState(cardGeo)
            val scaleNow by rememberUpdatedState(s)
            val hasRealTrack by rememberUpdatedState(realTrack != null)

            IslandPreviewPhoneBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((boxH / density).dp)
                    .pointerInput(Unit) {
                        detectTapGestures { o ->
                            val g = geoNow
                            val x = (o.x - size.width / 2f) / scaleNow + g.card.centerX()
                            val y = (o.y - size.height / 2f) / scaleNow + g.card.centerY()
                            val r = cardRenderer
                            when {
                                r.hitLyrics.contains(x, y) || (page.target > 0.5f && g.card.contains(x, y)) -> {
                                    page.animateTo(if (page.target > 0.5f) 0f else 1f)
                                }
                                r.hitProgress.contains(x, y) && durMs > 0L -> {
                                    val frac = ((x - r.hitProgress.left) / r.hitProgress.width()).coerceIn(0f, 1f)
                                    val target = (frac * durMs).toLong()
                                    if (hasRealTrack) onSeekTo(target) else samplePositionMs = target
                                }
                                r.hitPlay.contains(x, y) -> {
                                    if (hasRealTrack) onTogglePlayPause() else samplePlaying = !samplePlaying
                                }
                                r.hitPrev.contains(x, y) -> {
                                    if (hasRealTrack) onSkipPrevious() else samplePositionMs = 0L
                                }
                                r.hitNext.contains(x, y) -> {
                                    if (hasRealTrack) onSkipNext() else samplePositionMs = 0L
                                }
                                r.hitFavorite.contains(x, y) -> {
                                    if (hasRealTrack) onToggleFavorite() else sampleFavorite = !sampleFavorite
                                }
                            }
                        }
                    }
                    .testTag("dynamic_island_card_preview"),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    tick
                    fillFrame(cardFrame, 1f)
                    cardFrame.holeX = Float.NaN
                    drawIntoCanvas { c ->
                        val n = c.nativeCanvas
                        n.save()
                        n.translate(size.width / 2f, size.height / 2f)
                        n.scale(s, s)
                        cardRenderer.draw(
                            n,
                            cardGeo,
                            cardFrame,
                            cardGeo.card.centerX(),
                            cardGeo.card.centerY(),
                            cfg.opacity / 100f,
                        )
                        n.restore()
                    }
                }
            }
        }

        Text(
            text = stringResource(R.string.island_preview_hint),
            style = MaterialTheme.typography.bodySmall,
            fontSize = 12.sp,
            color = colors.textSecondary,
            modifier = Modifier.padding(start = 6.dp, top = 8.dp),
        )
    }
}

@Composable
fun SpectrumVisualizerBar(
    bands: List<Float>,
    barColor: Color,
    secondaryColor: Color = barColor.copy(alpha = 0.65f),
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val count = bands.size.coerceAtLeast(1)
        val totalW = size.width
        val gap = (totalW / count) * 0.36f
        val barW = ((totalW - gap * (count - 1)) / count).coerceAtLeast(2.2f)
        val brush = Brush.verticalGradient(listOf(barColor, secondaryColor))

        bands.forEachIndexed { index, raw ->
            val level = raw.coerceIn(0.18f, 1.0f)
            val barH = size.height * level
            val x = index * (barW + gap)
            val y = (size.height - barH) / 2f
            drawRoundRect(
                brush = brush,
                topLeft = Offset(x, y),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}
