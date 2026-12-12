package app.orbitune.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.orbitune.data.model.LyricsState
import app.orbitune.data.model.Track
import app.orbitune.i18n.AppStrings
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import kotlinx.coroutines.launch

@Composable
fun LyricVideoStudioDialog(
    track: Track,
    lyricsState: LyricsState,
    paletteColors: List<Color>,
    playbackPositionMs: Long,
    playbackDurationMs: Long,
    localAudioPath: String? = null,
    onDismiss: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    val safeDurationMs = playbackDurationMs.coerceAtLeast(15_000L)
    val initialStart = playbackPositionMs.coerceIn(0L, (safeDurationMs - 15_000L).coerceAtLeast(0L))
    val initialEnd = (initialStart + 20_000L).coerceAtMost(safeDurationMs)

    var config by remember(track.id) {
        mutableStateOf(
            LyricVideoStudioConfig(
                particleStyle = VideoParticleStyle.NONE,
                startMs = initialStart,
                endMs = initialEnd.coerceAtLeast(initialStart + 5_000L),
            ),
        )
    }

    var isPreviewPlaying by remember { mutableStateOf(true) }
    var previewPosMs by remember(track.id) { mutableLongStateOf(config.startMs) }
    var elapsedSec by remember { mutableFloatStateOf(0f) }
    var coverBitmap by remember(track.thumbnailUrl) { mutableStateOf<Bitmap?>(null) }
    var isExporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(track.thumbnailUrl) {
        coverBitmap = loadBitmapForCard(context, track.thumbnailUrl)
    }

    LaunchedEffect(isPreviewPlaying, config.startMs, config.endMs) {
        if (!isPreviewPlaying) return@LaunchedEffect
        var lastNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastNs != 0L) {
                    val deltaSec = ((frameNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.08f)
                    elapsedSec += deltaSec
                    val nextMs = previewPosMs + (deltaSec * 1000f).toLong()
                    previewPosMs = if (nextMs > config.endMs) config.startMs else nextMs
                }
                lastNs = frameNs
            }
        }
    }

    val accentArgb = remember(paletteColors) {
        paletteColors.getOrElse(1) { Color(0xFF5A9DF8) }.toArgb()
    }
    val particles = remember(config.particleStyle, config.particleDensity, track.id) {
        VideoParticleEngine.generateParticles(
            style = config.particleStyle,
            density = config.particleDensity,
            seed = track.id.hashCode(),
        )
    }

    Dialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .testTag("lyric_video_studio_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = s.videoStudioTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(
                        onClick = { if (!isExporting) onDismiss() },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = s.close)
                    }
                }

                // 16:9 Live Preview Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF050609))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawVinylLyricVideoFrame(
                            canvas = drawContext.canvas.nativeCanvas,
                            width = size.width,
                            height = size.height,
                            track = track,
                            lines = lyricsState.lines,
                            currentPosMs = previewPosMs,
                            elapsedPreviewSec = elapsedSec,
                            coverBitmap = coverBitmap,
                            config = config,
                            particles = particles,
                            accentArgb = accentArgb,
                        )
                    }
                    IconButton(
                        onClick = { isPreviewPlaying = !isPreviewPlaying },
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f))
                            .testTag("video_studio_preview_play"),
                    ) {
                        Icon(
                            imageVector = if (isPreviewPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPreviewPlaying) s.pause else s.play,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // Duration Range Trimmer Bar (Max 45s clip)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val clipSec = ((config.endMs - config.startMs) / 1000L).coerceAtLeast(1L)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = formatLocalized(
                                s.videoStudioRangeFmt,
                                formatMillis(config.startMs),
                                formatMillis(config.endMs),
                                clipSec,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = formatMillis(previewPosMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    RangeSlider(
                        value = config.startMs.toFloat()..config.endMs.toFloat(),
                        onValueChange = { range ->
                            val start = range.start.toLong().coerceIn(0L, safeDurationMs - 3_000L)
                            val rawEnd = range.endInclusive.toLong().coerceIn(start + 3_000L, safeDurationMs)
                            val clampedEnd = rawEnd.coerceAtMost(start + 45_000L)
                            config = config.copy(startMs = start, endMs = clampedEnd)
                            previewPosMs = previewPosMs.coerceIn(start, clampedEnd)
                        },
                        valueRange = 0f..safeDurationMs.toFloat(),
                        modifier = Modifier.testTag("video_studio_duration_bar"),
                    )
                }

                // Particle Style Picker (Zero emojis — real Canvas physics particles + None option)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = s.videoStudioParticlesTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        VideoParticleStyle.entries.forEach { style ->
                            FilterChip(
                                selected = config.particleStyle == style,
                                onClick = { config = config.copy(particleStyle = style) },
                                label = { Text(particleStyleLabel(style, s)) },
                                modifier = Modifier.testTag("video_particle_${style.name.lowercase()}"),
                            )
                        }
                    }
                    if (config.particleStyle != VideoParticleStyle.NONE) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = s.videoStudioDensityLabel,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.width(86.dp),
                            )
                            Slider(
                                value = config.particleDensity,
                                onValueChange = { config = config.copy(particleDensity = it) },
                                valueRange = 0.2f..1.0f,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // Toggle Chips: Y2K Chrome Frame, Crown, Spectrum Dots
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = config.showChromeFrame,
                        onClick = { config = config.copy(showChromeFrame = !config.showChromeFrame) },
                        label = { Text(s.videoStudioChromeFrame) },
                    )
                    FilterChip(
                        selected = config.showCrownBadge,
                        onClick = { config = config.copy(showCrownBadge = !config.showCrownBadge) },
                        label = { Text(s.videoStudioCrown) },
                    )
                    FilterChip(
                        selected = config.showSpectrumDots,
                        onClick = { config = config.copy(showSpectrumDots = !config.showSpectrumDots) },
                        label = { Text(s.videoStudioSpectrum) },
                    )
                }

                OutlinedTextField(
                    value = config.handleText,
                    onValueChange = { config = config.copy(handleText = it.take(24)) },
                    label = { Text(s.videoStudioHandleLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (isExporting) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { exportProgress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = formatLocalized(s.videoStudioExportingFmt, (exportProgress * 100).toInt()),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isExporting,
                    ) {
                        Text(s.cancel)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (isExporting) return@Button
                            isExporting = true
                            exportProgress = 0f
                            scope.launch {
                                val file = exportLyricVideoMp4(
                                    context = context,
                                    track = track,
                                    lines = lyricsState.lines,
                                    config = config,
                                    accentArgb = accentArgb,
                                    localAudioPath = localAudioPath,
                                    onProgress = { exportProgress = it },
                                )
                                isExporting = false
                                if (file != null) {
                                    onShowMessage(s.videoStudioExportSuccessToast)
                                    shareExportedMp4Video(context, file, s.videoStudioTitle)
                                    onDismiss()
                                } else {
                                    onShowMessage(s.videoStudioExportFailedToast)
                                }
                            }
                        },
                        enabled = !isExporting,
                        modifier = Modifier.testTag("video_studio_export_btn"),
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.videoStudioExportAction)
                    }
                }
            }
        }
    }
}

private fun particleStyleLabel(style: VideoParticleStyle, s: AppStrings): String = when (style) {
    VideoParticleStyle.NONE -> s.videoParticleNone
    VideoParticleStyle.BOKEH_LIGHTS -> s.videoParticleBokeh
    VideoParticleStyle.STARDUST -> s.videoParticleStardust
    VideoParticleStyle.FIREFLIES -> s.videoParticleFireflies
    VideoParticleStyle.EMBERS -> s.videoParticleEmbers
    VideoParticleStyle.CRYSTAL_SNOW -> s.videoParticleSnow
}
