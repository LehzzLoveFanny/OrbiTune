package app.orbitune.ui.components

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.graphics.ColorUtils
import app.orbitune.data.model.LyricLineUi
import app.orbitune.data.model.Track
import app.orbitune.lyrics.OrbiTuneLyricsParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class VideoParticleStyle {
    NONE,
    BOKEH_LIGHTS,
    STARDUST,
    FIREFLIES,
    EMBERS,
    CRYSTAL_SNOW,
}

data class LyricVideoStudioConfig(
    val particleStyle: VideoParticleStyle = VideoParticleStyle.NONE,
    val particleDensity: Float = 0.65f,
    val showChromeFrame: Boolean = true,
    val showCrownBadge: Boolean = true,
    val showSpectrumDots: Boolean = true,
    val handleText: String = "@OrbiTune",
    val startMs: Long = 0L,
    val endMs: Long = 20_000L,
)

data class ProceduralParticle(
    val id: Int,
    val xFrac: Float,
    val yFrac: Float,
    val radiusFrac: Float,
    val speedX: Float,
    val speedY: Float,
    val phase: Float,
    val alpha: Float,
    val hueMix: Float,
)

object VideoParticleEngine {
    fun generateParticles(
        style: VideoParticleStyle,
        density: Float,
        seed: Int = 42,
    ): List<ProceduralParticle> {
        if (style == VideoParticleStyle.NONE) return emptyList()
        val maxCount = when (style) {
            VideoParticleStyle.NONE -> 0
            VideoParticleStyle.BOKEH_LIGHTS -> 22
            VideoParticleStyle.STARDUST -> 56
            VideoParticleStyle.FIREFLIES -> 32
            VideoParticleStyle.EMBERS -> 48
            VideoParticleStyle.CRYSTAL_SNOW -> 44
        }
        val count = (maxCount * density.coerceIn(0.15f, 1.0f)).toInt().coerceAtLeast(4)
        val rng = Random(seed + style.ordinal * 997)
        return List(count) { idx ->
            val dirY = when (style) {
                VideoParticleStyle.EMBERS -> -(0.04f + rng.nextFloat() * 0.08f)
                VideoParticleStyle.CRYSTAL_SNOW -> (0.03f + rng.nextFloat() * 0.06f)
                VideoParticleStyle.BOKEH_LIGHTS -> -(0.008f + rng.nextFloat() * 0.018f)
                else -> (rng.nextFloat() - 0.5f) * 0.035f
            }
            val dirX = when (style) {
                VideoParticleStyle.CRYSTAL_SNOW -> (rng.nextFloat() - 0.5f) * 0.024f
                VideoParticleStyle.EMBERS -> (rng.nextFloat() - 0.5f) * 0.030f
                else -> (rng.nextFloat() - 0.5f) * 0.025f
            }
            val r = when (style) {
                VideoParticleStyle.BOKEH_LIGHTS -> 0.018f + rng.nextFloat() * 0.038f
                VideoParticleStyle.STARDUST -> 0.0020f + rng.nextFloat() * 0.0042f
                VideoParticleStyle.FIREFLIES -> 0.0045f + rng.nextFloat() * 0.0065f
                VideoParticleStyle.EMBERS -> 0.0025f + rng.nextFloat() * 0.0045f
                VideoParticleStyle.CRYSTAL_SNOW -> 0.0035f + rng.nextFloat() * 0.0055f
                VideoParticleStyle.NONE -> 0f
            }
            ProceduralParticle(
                id = idx,
                xFrac = rng.nextFloat(),
                yFrac = rng.nextFloat(),
                radiusFrac = r,
                speedX = dirX,
                speedY = dirY,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = 0.40f + rng.nextFloat() * 0.55f,
                hueMix = rng.nextFloat(),
            )
        }
    }

    fun drawParticlesOnCanvas(
        canvas: Canvas,
        width: Float,
        height: Float,
        timeSec: Float,
        style: VideoParticleStyle,
        particles: List<ProceduralParticle>,
        accentArgb: Int,
    ) {
        if (style == VideoParticleStyle.NONE || particles.isEmpty()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val minDim = min(width, height)

        for (p in particles) {
            val wobble = sin(timeSec * 1.4f + p.phase) * 0.018f
            val xFrac = (((p.xFrac + p.speedX * timeSec + wobble) % 1f) + 1f) % 1f
            val yFrac = (((p.yFrac + p.speedY * timeSec) % 1f) + 1f) % 1f
            val cx = xFrac * width
            val cy = yFrac * height
            val r = (p.radiusFrac * minDim).coerceAtLeast(1.5f)
            val pulse = (0.55f + 0.45f * sin(timeSec * 2.4f + p.phase)).coerceIn(0.2f, 1f)
            val alphaInt = (p.alpha * pulse * 255f).toInt().coerceIn(15, 255)

            when (style) {
                VideoParticleStyle.BOKEH_LIGHTS -> {
                    val col = ColorUtils.blendARGB(accentArgb, AndroidColor.WHITE, p.hueMix * 0.45f)
                    val cInner = ColorUtils.setAlphaComponent(col, (alphaInt * 0.48f).toInt())
                    val cEdge = ColorUtils.setAlphaComponent(col, 0)
                    paint.style = Paint.Style.FILL
                    paint.shader = RadialGradient(cx, cy, r * 1.6f, intArrayOf(cInner, cEdge), null, Shader.TileMode.CLAMP)
                    canvas.drawCircle(cx, cy, r * 1.6f, paint)
                    paint.shader = null
                }
                VideoParticleStyle.STARDUST -> {
                    paint.shader = null
                    paint.style = Paint.Style.FILL
                    val col = ColorUtils.blendARGB(AndroidColor.WHITE, accentArgb, p.hueMix * 0.35f)
                    paint.color = ColorUtils.setAlphaComponent(col, alphaInt)
                    canvas.drawCircle(cx, cy, r, paint)
                    if (p.id % 3 == 0) {
                        paint.strokeWidth = (r * 0.42f).coerceAtLeast(1f)
                        val ray = r * 2.5f
                        canvas.drawLine(cx - ray, cy, cx + ray, cy, paint)
                        canvas.drawLine(cx, cy - ray, cx, cy + ray, paint)
                    }
                }
                VideoParticleStyle.FIREFLIES -> {
                    val fireCol = ColorUtils.blendARGB(0xFFFFD875.toInt(), accentArgb, p.hueMix * 0.3f)
                    val cCore = ColorUtils.setAlphaComponent(fireCol, alphaInt)
                    val cHalo = ColorUtils.setAlphaComponent(fireCol, 0)
                    paint.style = Paint.Style.FILL
                    paint.shader = RadialGradient(cx, cy, r * 2.8f, intArrayOf(cCore, cHalo), null, Shader.TileMode.CLAMP)
                    canvas.drawCircle(cx, cy, r * 2.8f, paint)
                    paint.shader = null
                    paint.color = ColorUtils.setAlphaComponent(AndroidColor.WHITE, alphaInt)
                    canvas.drawCircle(cx, cy, r * 0.55f, paint)
                }
                VideoParticleStyle.EMBERS -> {
                    val emberCol = ColorUtils.blendARGB(0xFFFF6B3D.toInt(), 0xFFFFC145.toInt(), p.hueMix)
                    paint.shader = RadialGradient(
                        cx,
                        cy,
                        r * 2.1f,
                        intArrayOf(
                            ColorUtils.setAlphaComponent(emberCol, alphaInt),
                            ColorUtils.setAlphaComponent(emberCol, 0),
                        ),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                    paint.style = Paint.Style.FILL
                    canvas.drawCircle(cx, cy, r * 2.1f, paint)
                    paint.shader = null
                    paint.color = ColorUtils.setAlphaComponent(0xFFFFE7A3.toInt(), alphaInt)
                    canvas.drawCircle(cx, cy, r * 0.65f, paint)
                }
                VideoParticleStyle.CRYSTAL_SNOW -> {
                    paint.shader = null
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = (r * 0.34f).coerceAtLeast(1.2f)
                    paint.color = ColorUtils.setAlphaComponent(0xFFDCEBFF.toInt(), alphaInt)
                    for (arm in 0 until 3) {
                        val ang = arm * (PI / 3.0) + timeSec * 0.3f + p.phase
                        val dx = (cos(ang) * r * 1.9f).toFloat()
                        val dy = (sin(ang) * r * 1.9f).toFloat()
                        canvas.drawLine(cx - dx, cy - dy, cx + dx, cy + dy, paint)
                    }
                    paint.style = Paint.Style.FILL
                    canvas.drawCircle(cx, cy, r * 0.45f, paint)
                }
                VideoParticleStyle.NONE -> Unit
            }
        }
    }
}

fun drawVinylLyricVideoFrame(
    canvas: Canvas,
    width: Float,
    height: Float,
    track: Track,
    lines: List<LyricLineUi>,
    currentPosMs: Long,
    elapsedPreviewSec: Float,
    coverBitmap: Bitmap?,
    config: LyricVideoStudioConfig,
    particles: List<ProceduralParticle>,
    accentArgb: Int,
) {
    // 1. Deep Obsidian Canvas Backdrop (16:9)
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, width, height,
            intArrayOf(
                0xFF050609.toInt(),
                ColorUtils.blendARGB(0xFF090D14.toInt(), accentArgb, 0.14f),
                0xFF040507.toInt(),
            ),
            null,
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, width, height, bgPaint)

    // Subtle atmospheric radial spotlight behind lyrics & vinyl
    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            width * 0.72f, height * 0.48f, height * 0.65f,
            intArrayOf(ColorUtils.setAlphaComponent(accentArgb, 42), 0),
            null,
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, width, height, glowPaint)

    // 2. Procedural Physics Particles (if enabled)
    VideoParticleEngine.drawParticlesOnCanvas(
        canvas = canvas,
        width = width,
        height = height,
        timeSec = elapsedPreviewSec,
        style = config.particleStyle,
        particles = particles,
        accentArgb = accentArgb,
    )

    // 3. Left Half: Swept Karaoke Lyrics Stack (prev dimmed -> active glowing -> next dimmed)
    val vocalLines = lines.filter { !it.isInstrumental && it.text.isNotBlank() }
    val activeIdx = OrbiTuneLyricsParser.findActiveLineIndex(vocalLines, currentPosMs).coerceAtLeast(0)
    val lyricsLeft = width * 0.055f
    val lyricsWidth = (width * 0.43f).toInt().coerceAtLeast(120)

    val activeLine = vocalLines.getOrNull(activeIdx)
    val prevLine = vocalLines.getOrNull(activeIdx - 1)
    val nextLine = vocalLines.getOrNull(activeIdx + 1)
    val next2Line = vocalLines.getOrNull(activeIdx + 2)

    val centerY = height * 0.47f
    val activeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = height * 0.068f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val dimTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(AndroidColor.WHITE, 92)
        textSize = height * 0.048f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    if (activeLine != null) {
        // Compute word progress across active line
        val lineEnd = if (activeLine.endMs > activeLine.startMs) activeLine.endMs else activeLine.startMs + 2800L
        val lineProg = ((currentPosMs - activeLine.startMs).toFloat() / (lineEnd - activeLine.startMs).coerceAtLeast(400L).toFloat())
            .coerceIn(0.08f, 1f)

        val activeLayout = StaticLayout.Builder.obtain(activeLine.text, 0, activeLine.text.length, activeTextPaint, lyricsWidth)
            .setLineSpacing(4f, 1.12f)
            .build()
        val activeTop = centerY - activeLayout.height / 2f

        // Previous line above active
        if (prevLine != null) {
            val prevLayout = StaticLayout.Builder.obtain(prevLine.text, 0, prevLine.text.length, dimTextPaint, lyricsWidth)
                .setLineSpacing(2f, 1.08f)
                .build()
            canvas.save()
            canvas.translate(lyricsLeft, (activeTop - prevLayout.height - height * 0.045f).coerceAtLeast(height * 0.08f))
            prevLayout.draw(canvas)
            canvas.restore()
        }

        // Active line: dim base + swept bright highlight clip
        canvas.save()
        canvas.translate(lyricsLeft, activeTop)
        activeTextPaint.color = ColorUtils.setAlphaComponent(AndroidColor.WHITE, 128)
        activeLayout.draw(canvas)
        canvas.restore()

        val sweepW = lyricsWidth * lineProg
        canvas.save()
        canvas.clipRect(lyricsLeft, activeTop - 16f, lyricsLeft + sweepW, activeTop + activeLayout.height + 16f)
        canvas.translate(lyricsLeft, activeTop)
        activeTextPaint.color = AndroidColor.WHITE
        activeTextPaint.setShadowLayer(height * 0.025f, 0f, 0f, ColorUtils.setAlphaComponent(AndroidColor.WHITE, 175))
        activeLayout.draw(canvas)
        activeTextPaint.clearShadowLayer()
        canvas.restore()

        // Next lines below active
        var nextY = activeTop + activeLayout.height + height * 0.045f
        listOfNotNull(nextLine, next2Line).forEachIndexed { idx, upcoming ->
            val uPaint = TextPaint(dimTextPaint).apply {
                color = ColorUtils.setAlphaComponent(AndroidColor.WHITE, if (idx == 0) 96 else 56)
            }
            val uLayout = StaticLayout.Builder.obtain(upcoming.text, 0, upcoming.text.length, uPaint, lyricsWidth)
                .setLineSpacing(2f, 1.08f)
                .build()
            if (nextY + uLayout.height < height * 0.92f) {
                canvas.save()
                canvas.translate(lyricsLeft, nextY)
                uLayout.draw(canvas)
                canvas.restore()
                nextY += uLayout.height + height * 0.032f
            }
        }
    }

    // 4. Right Half: Vinyl Square + Optional Y2K Chrome Frame + Crown + @Handle + @Artist + Spectrum Dots
    val boxSize = height * 0.58f
    val boxCenterX = width * 0.72f
    val boxCenterY = height * 0.49f
    val boxLeft = boxCenterX - boxSize / 2f
    val boxTop = boxCenterY - boxSize / 2f
    val frameRect = RectF(boxLeft, boxTop, boxLeft + boxSize, boxTop + boxSize)

    // Top @Handle
    if (config.handleText.isNotBlank()) {
        val handlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(AndroidColor.WHITE, 235)
            textSize = height * 0.036f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(config.handleText.trim(), boxCenterX, boxTop - height * 0.038f, handlePaint)
    }

    // Optional Y2K Chrome Frame
    if (config.showChromeFrame) {
        val chromeStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = height * 0.016f
            shader = LinearGradient(
                frameRect.left, frameRect.top, frameRect.right, frameRect.bottom,
                intArrayOf(
                    0xFFFFFFFF.toInt(),
                    0xFF6B778C.toInt(),
                    0xFFE5EEF9.toInt(),
                    0xFF434C5C.toInt(),
                    0xFFFFFFFF.toInt(),
                ),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(frameRect, height * 0.025f, height * 0.025f, chromeStroke)

        // Metallic corner L-brackets / Y2K tech rivets
        val bracketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE8F1FC.toInt()
            style = Paint.Style.STROKE
            strokeWidth = height * 0.008f
            strokeCap = Paint.Cap.ROUND
        }
        val bLen = boxSize * 0.14f
        val pad = height * 0.018f
        // Top-left bracket
        canvas.drawLine(frameRect.left - pad, frameRect.top + bLen, frameRect.left - pad, frameRect.top - pad, bracketPaint)
        canvas.drawLine(frameRect.left - pad, frameRect.top - pad, frameRect.left + bLen, frameRect.top - pad, bracketPaint)
        // Bottom-right bracket
        canvas.drawLine(frameRect.right + pad, frameRect.bottom - bLen, frameRect.right + pad, frameRect.bottom + pad, bracketPaint)
        canvas.drawLine(frameRect.right + pad, frameRect.bottom + pad, frameRect.right - bLen, frameRect.bottom + pad, bracketPaint)
    }

    // Crown badge at top-right of the vinyl frame (matching screenshot)
    if (config.showCrownBadge) {
        canvas.save()
        canvas.translate(frameRect.right + height * 0.01f, frameRect.top - height * 0.015f)
        canvas.rotate(24f)
        val cW = height * 0.075f
        val cH = height * 0.052f
        val crownPath = Path().apply {
            moveTo(-cW * 0.48f, cH * 0.40f)
            lineTo(-cW * 0.56f, -cH * 0.35f)
            lineTo(-cW * 0.22f, 0f)
            lineTo(0f, -cH * 0.52f)
            lineTo(cW * 0.22f, 0f)
            lineTo(cW * 0.56f, -cH * 0.35f)
            lineTo(cW * 0.48f, cH * 0.40f)
            close()
        }
        val crownPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(-cW / 2f, -cH / 2f, cW / 2f, cH / 2f, 0xFFFFFFFF.toInt(), 0xFF9EB2C9.toInt(), Shader.TileMode.CLAMP)
            style = Paint.Style.FILL
        }
        canvas.drawPath(crownPath, crownPaint)
        canvas.restore()
    }

    // Spinning Vinyl Disc inside frame
    val discRadius = boxSize * 0.465f
    val rotDeg = (elapsedPreviewSec * 42f) % 360f
    canvas.save()
    canvas.rotate(rotDeg, boxCenterX, boxCenterY)

    // Vinyl dark platter + radial sheen
    val discPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            boxCenterX, boxCenterY, discRadius,
            intArrayOf(0xFF232833.toInt(), 0xFF0C0E13.toInt(), 0xFF181C25.toInt(), 0xFF07090D.toInt()),
            null,
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawCircle(boxCenterX, boxCenterY, discRadius, discPaint)

    // Subtle concentric vinyl grooves
    val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.4f
    }
    for (g in 1..11) {
        groovePaint.color = ColorUtils.setAlphaComponent(AndroidColor.WHITE, if (g % 3 == 0) 28 else 13)
        canvas.drawCircle(boxCenterX, boxCenterY, discRadius * (0.45f + g * 0.048f), groovePaint)
    }

    // Circular Album Art inside vinyl center
    val labelRadius = discRadius * 0.58f
    val labelRect = RectF(boxCenterX - labelRadius, boxCenterY - labelRadius, boxCenterX + labelRadius, boxCenterY + labelRadius)
    if (coverBitmap != null) {
        val clipSave = canvas.save()
        val circlePath = Path().apply { addCircle(boxCenterX, boxCenterY, labelRadius, Path.Direction.CW) }
        canvas.clipPath(circlePath)
        canvas.drawBitmap(coverBitmap, null, labelRect, Paint(Paint.FILTER_BITMAP_FLAG))
        canvas.restoreToCount(clipSave)
    } else {
        val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentArgb }
        canvas.drawCircle(boxCenterX, boxCenterY, labelRadius, fallbackPaint)
    }

    // Inner spindle ring + hole (orange/accent ring like screenshot)
    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.blendARGB(0xFFE95C2B.toInt(), accentArgb, 0.25f)
        style = Paint.Style.STROKE
        strokeWidth = discRadius * 0.055f
    }
    canvas.drawCircle(boxCenterX, boxCenterY, discRadius * 0.14f, ringPaint)
    val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF050609.toInt() }
    canvas.drawCircle(boxCenterX, boxCenterY, discRadius * 0.065f, holePaint)
    canvas.restore()

    // Right Vertical @ArtistName
    if (track.artist.isNotBlank()) {
        val artistHandle = "@${track.artist.take(26)}"
        val vPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(AndroidColor.WHITE, 215)
            textSize = height * 0.032f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.save()
        canvas.translate(frameRect.right + height * 0.095f, boxCenterY)
        canvas.rotate(90f)
        canvas.drawText(artistHandle, 0f, 0f, vPaint)
        canvas.restore()
    }

    // Bottom Pill-Dot Spectrum Visualizer below vinyl box
    if (config.showSpectrumDots) {
        val barCount = 30
        val barGap = (boxSize / barCount)
        val barW = (barGap * 0.56f).coerceAtLeast(2.5f)
        val specCenterY = frameRect.bottom + height * 0.088f
        val maxBarH = height * 0.068f
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE }
        for (i in 0 until barCount) {
            val env = sin(i / barCount.toFloat() * PI).toFloat().coerceIn(0.25f, 1f)
            val wave = (0.35f + 0.65f * abs(sin(elapsedPreviewSec * 5.2f + i * 0.55f)))
            val barH = (maxBarH * env * wave).coerceAtLeast(barW * 1.4f)
            val bx = frameRect.left + i * barGap + barGap / 2f
            barPaint.alpha = (165 + (wave * 90).toInt()).coerceIn(130, 255)
            canvas.drawRoundRect(
                RectF(bx - barW / 2f, specCenterY - barH / 2f, bx + barW / 2f, specCenterY + barH / 2f),
                barW / 2f,
                barW / 2f,
                barPaint,
            )
        }
    }
}

suspend fun exportLyricVideoMp4(
    context: Context,
    track: Track,
    lines: List<LyricLineUi>,
    config: LyricVideoStudioConfig,
    accentArgb: Int,
    localAudioPath: String? = null,
    onProgress: (Float) -> Unit,
): File? = withContext(Dispatchers.IO) {
    runCatching {
        val width = 1280
        val height = 720
        val fps = 24
        val clipDurationMs = (config.endMs - config.startMs).coerceIn(3_000L, 45_000L)
        val totalFrames = ((clipDurationMs / 1000.0) * fps).toInt().coerceIn(48, fps * 45)
        val frameDurationUs = 1_000_000L / fps

        val coverBitmap = loadBitmapForCard(context, track.thumbnailUrl)
        val particles = VideoParticleEngine.generateParticles(
            style = config.particleStyle,
            density = config.particleDensity,
            seed = track.id.hashCode(),
        )

        val outDir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val outFile = File(outDir, "orbitune_vinyl_${System.currentTimeMillis()}.mp4")

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 4_200_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val inputSurface = encoder.createInputSurface()
        encoder.start()

        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var videoTrackIndex = -1
        var audioTrackIndex = -1
        var muxerStarted = false

        val audioExtractor = localAudioPath?.takeIf { File(it).exists() }?.let { path ->
            runCatching {
                MediaExtractor().apply {
                    setDataSource(path)
                    var selected = -1
                    for (i in 0 until trackCount) {
                        val tf = getTrackFormat(i)
                        val mime = tf.getString(MediaFormat.KEY_MIME).orEmpty()
                        if (mime.startsWith("audio/")) {
                            selected = i
                            selectTrack(i)
                            break
                        }
                    }
                    if (selected < 0) {
                        release()
                        return@runCatching null
                    }
                    seekTo(config.startMs * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                }
            }.getOrNull()
        }

        val bufferInfo = MediaCodec.BufferInfo()
        try {
            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) encoder.signalEndOfInputStream()
                while (true) {
                    val outIdx = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                    if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        if (!endOfStream) break
                    } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        if (!muxerStarted) {
                            videoTrackIndex = muxer.addTrack(encoder.outputFormat)
                            if (audioExtractor != null) {
                                runCatching {
                                    for (i in 0 until audioExtractor.trackCount) {
                                        val tf = audioExtractor.getTrackFormat(i)
                                        if (tf.getString(MediaFormat.KEY_MIME).orEmpty().startsWith("audio/")) {
                                            audioTrackIndex = muxer.addTrack(tf)
                                            break
                                        }
                                    }
                                }
                            }
                            muxer.start()
                            muxerStarted = true
                        }
                    } else if (outIdx >= 0) {
                        val encoded = encoder.getOutputBuffer(outIdx)
                        if (encoded != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size > 0 && muxerStarted) {
                            encoded.position(bufferInfo.offset)
                            encoded.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(videoTrackIndex, encoded, bufferInfo)
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    }
                }
            }

            for (frameIdx in 0 until totalFrames) {
                val canvas = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    inputSurface.lockHardwareCanvas()
                } else {
                    inputSurface.lockCanvas(null)
                }
                val elapsedSec = frameIdx.toFloat() / fps.toFloat()
                val curMs = config.startMs + (elapsedSec * 1000f).toLong()
                drawVinylLyricVideoFrame(
                    canvas = canvas,
                    width = width.toFloat(),
                    height = height.toFloat(),
                    track = track,
                    lines = lines,
                    currentPosMs = curMs,
                    elapsedPreviewSec = elapsedSec,
                    coverBitmap = coverBitmap,
                    config = config,
                    particles = particles,
                    accentArgb = accentArgb,
                )
                inputSurface.unlockCanvasAndPost(canvas)
                drainEncoder(endOfStream = false)
                onProgress((frameIdx + 1).toFloat() / totalFrames.toFloat())
            }
            drainEncoder(endOfStream = true)

            if (audioExtractor != null && audioTrackIndex >= 0 && muxerStarted) {
                val audioBuf = ByteBuffer.allocate(256 * 1024)
                val audioInfo = MediaCodec.BufferInfo()
                val baseUs = config.startMs * 1000L
                val maxAudioUs = clipDurationMs * 1000L
                while (true) {
                    val sampleSize = audioExtractor.readSampleData(audioBuf, 0)
                    if (sampleSize < 0) break
                    val sampleTime = audioExtractor.sampleTime - baseUs
                    if (sampleTime > maxAudioUs) break
                    if (sampleTime >= 0L) {
                        audioInfo.offset = 0
                        audioInfo.size = sampleSize
                        audioInfo.presentationTimeUs = sampleTime
                        audioInfo.flags = audioExtractor.sampleFlags
                        muxer.writeSampleData(audioTrackIndex, audioBuf, audioInfo)
                    }
                    audioExtractor.advance()
                }
            }
        } finally {
            runCatching { audioExtractor?.release() }
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            runCatching { inputSurface.release() }
            if (muxerStarted) {
                runCatching { muxer.stop() }
            }
            runCatching { muxer.release() }
        }

        // Save copy into MediaStore Videos on Android 10+ (zero permissions required!)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, outFile.name)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/OrbiTune")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val destUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                if (destUri != null) {
                    resolver.openOutputStream(destUri)?.use { out ->
                        FileInputStream(outFile).use { inp -> inp.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    resolver.update(destUri, values, null, null)
                }
            }
        }

        outFile
    }.getOrNull()
}

fun shareExportedMp4Video(
    context: Context,
    file: File,
    chooserTitle: String,
): Boolean = runCatching {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(
        Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
    )
    true
}.getOrDefault(false)
