package app.orbitune.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.orbitune.data.model.SeekBarStyle
import app.orbitune.data.model.SongMoment
import app.orbitune.ui.theme.SilverBlueGlow
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun StyledPlayerSeekBar(
    style: SeekBarStyle,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    spectrumBands: List<Float>,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = SilverBlueGlow,
    inkColor: Color = Color.White,
    interactive: Boolean = true,
    barHeight: Dp = 32.dp,
    moments: List<SongMoment> = emptyList(),
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    val baseFraction = (positionMs.coerceIn(0L, safeDuration).toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(baseFraction) }
    val displayFraction = if (isDragging) dragFraction else baseFraction

    val latestDuration by rememberUpdatedState(safeDuration)
    val latestOnSeek by rememberUpdatedState(onSeekTo)

    val pointerModifier = if (interactive) {
        Modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    latestOnSeek((frac * latestDuration).toLong())
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragFraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        latestOnSeek((dragFraction * latestDuration).toLong())
                        isDragging = false
                    },
                    onDragCancel = {
                        isDragging = false
                    },
                )
            }
    } else {
        Modifier
    }

    val animatedFraction by animateFloatAsState(
        targetValue = displayFraction,
        animationSpec = tween(durationMillis = if (isDragging) 0 else 100),
        label = "seekbar_frac",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .then(pointerModifier)
            .testTag("now_playing_seekbar"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cy = h / 2f
            val progressX = (w * animatedFraction).coerceIn(0f, w)

            when (style) {
                SeekBarStyle.CLASSIC_CAPSULE -> {
                    val trackH = if (isDragging) 7.dp.toPx() else 5.dp.toPx()
                    val r = CornerRadius(trackH / 2f, trackH / 2f)
                    drawRoundRect(
                        color = inkColor.copy(alpha = 0.22f),
                        topLeft = Offset(0f, cy - trackH / 2f),
                        size = Size(w, trackH),
                        cornerRadius = r,
                    )
                    if (progressX > 1f) {
                        drawRoundRect(
                            color = inkColor.copy(alpha = 0.90f),
                            topLeft = Offset(0f, cy - trackH / 2f),
                            size = Size(progressX, trackH),
                            cornerRadius = r,
                        )
                    }
                    if (isDragging) {
                        drawCircle(
                            color = inkColor.copy(alpha = 0.22f),
                            radius = 10.dp.toPx(),
                            center = Offset(progressX, cy),
                        )
                        drawCircle(
                            color = inkColor,
                            radius = 6.5.dp.toPx(),
                            center = Offset(progressX, cy),
                        )
                    }
                }

                SeekBarStyle.WAVEFORM_BARS -> {
                    val barCount = 36
                    val slotW = w / barCount
                    val barW = (slotW * 0.56f).coerceAtLeast(2.dp.toPx())
                    val maxBarH = h * 0.78f
                    val minBarH = h * 0.18f
                    for (i in 0 until barCount) {
                        val centerX = slotW * i + slotW / 2f
                        val barFrac = (i + 0.5f) / barCount
                        val baseEnvelope = (0.35f + 0.65f * abs(sin(i * 0.58f + 0.4f)))
                        val liveEnergy = if (isPlaying && spectrumBands.isNotEmpty()) {
                            val bIdx = (i * spectrumBands.size) / barCount
                            0.55f + 0.45f * spectrumBands.getOrElse(bIdx) { 0f }.coerceIn(0f, 1f)
                        } else {
                            0.72f
                        }
                        val barH = (minBarH + (maxBarH - minBarH) * baseEnvelope * liveEnergy).coerceIn(minBarH, maxBarH)
                        val isPassed = barFrac <= animatedFraction
                        val isCurrent = abs(barFrac - animatedFraction) < (1f / barCount)
                        val barColor = when {
                            isCurrent -> inkColor
                            isPassed -> inkColor.copy(alpha = 0.90f)
                            else -> inkColor.copy(alpha = 0.24f)
                        }
                        if (isCurrent) {
                            drawRoundRect(
                                color = accentColor.copy(alpha = 0.36f),
                                topLeft = Offset(centerX - barW * 0.9f, cy - barH * 0.56f),
                                size = Size(barW * 1.8f, barH * 1.12f),
                                cornerRadius = CornerRadius(barW, barW),
                            )
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(centerX - barW / 2f, cy - barH / 2f),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                        )
                    }
                }

                SeekBarStyle.NEON_GLOW -> {
                    val trackH = if (isDragging) 8.dp.toPx() else 6.dp.toPx()
                    val r = CornerRadius(trackH / 2f, trackH / 2f)
                    drawRoundRect(
                        color = inkColor.copy(alpha = 0.16f),
                        topLeft = Offset(0f, cy - trackH / 2f),
                        size = Size(w, trackH),
                        cornerRadius = r,
                    )
                    if (progressX > 2f) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(accentColor.copy(alpha = 0.42f), inkColor.copy(alpha = 0.55f)),
                                startX = 0f,
                                endX = progressX,
                            ),
                            topLeft = Offset(0f, cy - trackH * 1.25f),
                            size = Size(progressX, trackH * 2.5f),
                            cornerRadius = CornerRadius(trackH * 1.25f, trackH * 1.25f),
                        )
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(accentColor, inkColor),
                                startX = 0f,
                                endX = progressX,
                            ),
                            topLeft = Offset(0f, cy - trackH / 2f),
                            size = Size(progressX, trackH),
                            cornerRadius = r,
                        )
                    }
                    val thumbR = if (isDragging) 9.dp.toPx() else 6.5.dp.toPx()
                    drawCircle(
                        color = accentColor.copy(alpha = 0.40f),
                        radius = thumbR * 1.75f,
                        center = Offset(progressX, cy),
                    )
                    drawCircle(
                        color = inkColor,
                        radius = thumbR,
                        center = Offset(progressX, cy),
                    )
                }

                SeekBarStyle.SEGMENTED_DOTS -> {
                    val segments = 24
                    val gap = 4.dp.toPx()
                    val segW = ((w - gap * (segments - 1)) / segments).coerceAtLeast(3.dp.toPx())
                    val activeH = if (isDragging) 7.dp.toPx() else 6.dp.toPx()
                    val inactiveH = 4.dp.toPx()
                    for (i in 0 until segments) {
                        val x = i * (segW + gap)
                        val frac = (i + 0.5f) / segments
                        val passed = frac <= animatedFraction
                        val activeNow = abs(frac - animatedFraction) < (1f / segments)
                        val segH = if (activeNow) activeH * 1.35f else if (passed) activeH else inactiveH
                        drawRoundRect(
                            color = when {
                                activeNow -> inkColor
                                passed -> inkColor.copy(alpha = 0.90f)
                                else -> inkColor.copy(alpha = 0.25f)
                            },
                            topLeft = Offset(x, cy - segH / 2f),
                            size = Size(segW, segH),
                            cornerRadius = CornerRadius(segH / 2f, segH / 2f),
                        )
                    }
                }
            }

            if (moments.isNotEmpty() && safeDuration > 0L) {
                moments.forEach { moment ->
                    val frac = (moment.timestampMs.toFloat() / safeDuration.toFloat()).coerceIn(0.01f, 0.99f)
                    val mx = w * frac
                    val isNear = abs(frac - animatedFraction) < 0.025f
                    drawCircle(
                        color = accentColor.copy(alpha = if (isNear) 0.55f else 0.34f),
                        radius = if (isNear) 7.dp.toPx() else 5.dp.toPx(),
                        center = Offset(mx, cy),
                    )
                    drawCircle(
                        color = Color(0xFFFFD166),
                        radius = if (isNear) 3.4.dp.toPx() else 2.5.dp.toPx(),
                        center = Offset(mx, cy),
                    )
                }
            }
        }
    }
}
