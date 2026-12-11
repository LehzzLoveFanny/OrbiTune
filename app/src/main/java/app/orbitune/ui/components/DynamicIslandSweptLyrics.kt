package app.orbitune.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.orbitune.data.model.LyricLineUi
import app.orbitune.lyrics.OrbiTuneLyricsParser
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Renders a lyric line using the exact pixel-by-pixel horizontal gradient sweep animation
 * used by the OrbiTune Dynamic Island (`sweptText`), across every wrapped visual line.
 * Works identically for both word-timed lyrics and standard line-timed LRC tracks.
 */
@Composable
fun SweptDynamicLyricText(
    line: LyricLineUi,
    isActive: Boolean,
    isPlaying: Boolean,
    adjustedPosMs: Long,
    primaryInk: Color,
    mutedInk: Color,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
    activeShadow: Shadow? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    featherDp: Float = 14f,
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val featherPx = with(density) { featherDp.dp.toPx() }
    val rtl = remember(line.text) { isRtlText(line.text) }

    // Smooth per-frame interpolation between player position ticks so sweep glides at display Hz
    var framePosMs by remember(line.startMs, isActive) { mutableLongStateOf(adjustedPosMs) }
    LaunchedEffect(adjustedPosMs, isActive, isPlaying, line.startMs) {
        framePosMs = adjustedPosMs
        if (!isActive || !isPlaying) return@LaunchedEffect
        val basePos = adjustedPosMs
        val startNanos = withFrameNanos { it }
        while (true) {
            val nowNanos = withFrameNanos { it }
            val deltaMs = ((nowNanos - startNanos) / 1_000_000L).coerceIn(0L, 400L)
            framePosMs = basePos + deltaMs
        }
    }

    val effectivePosMs = if (isActive && isPlaying) framePosMs else adjustedPosMs
    val filledChars = remember(line, isActive, effectivePosMs) {
        if (!isActive || line.text.isEmpty()) {
            0f
        } else {
            computeLineFilledChars(line, effectivePosMs)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val maxWidthPx = with(density) { maxWidth.toPx().roundToInt().coerceAtLeast(1) }
        val layoutResult = remember(line.text, maxWidthPx, textStyle, maxLines, overflow) {
            textMeasurer.measure(
                text = line.text,
                style = textStyle,
                constraints = Constraints(maxWidth = maxWidthPx),
                maxLines = maxLines,
                overflow = overflow,
            )
        }
        val heightDp = with(density) { layoutResult.size.height.toDp() }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(heightDp),
        ) {
            if (!isActive) {
                drawText(
                    textLayoutResult = layoutResult,
                    color = mutedInk,
                )
                return@Canvas
            }

            val vPad = 8.dp.toPx()
            val totalLines = layoutResult.lineCount
            for (lineIdx in 0 until totalLines) {
                val lineStart = layoutResult.getLineStart(lineIdx)
                val lineEnd = layoutResult.getLineEnd(lineIdx, visibleEnd = true)
                val top = (layoutResult.getLineTop(lineIdx) - if (lineIdx == 0) vPad else 1f)
                    .coerceAtLeast(-vPad)
                val bottom = (layoutResult.getLineBottom(lineIdx) + if (lineIdx == totalLines - 1) vPad else 1f)
                    .coerceAtMost(size.height + vPad)

                val lineBrush: Brush = when {
                    lineEnd <= lineStart || filledChars >= lineEnd.toFloat() -> {
                        Brush.horizontalGradient(listOf(primaryInk, primaryInk))
                    }
                    filledChars <= lineStart.toFloat() -> {
                        Brush.horizontalGradient(listOf(mutedInk, mutedInk))
                    }
                    else -> {
                        val charIdx = filledChars.toInt().coerceIn(lineStart, (lineEnd - 1).coerceAtLeast(lineStart))
                        val frac = (filledChars - charIdx).coerceIn(0f, 1f)
                        val x0 = layoutResult.getHorizontalPosition(charIdx, usePrimaryDirection = true)
                        val x1 = if (charIdx + 1 <= lineEnd) {
                            layoutResult.getHorizontalPosition(charIdx + 1, usePrimaryDirection = true)
                        } else {
                            layoutResult.getLineRight(lineIdx)
                        }
                        val lineLeft = layoutResult.getLineLeft(lineIdx)
                        val lineRight = layoutResult.getLineRight(lineIdx)
                        val rawSweepX = x0 + (x1 - x0) * frac
                        val clampedSweepX = rawSweepX.coerceIn(
                            minOf(lineLeft, lineRight),
                            maxOf(lineLeft, lineRight),
                        )
                        val edgeHalf = max(featherPx, 4f)
                        val startX = clampedSweepX - edgeHalf
                        val endX = clampedSweepX + edgeHalf
                        if (rtl) {
                            Brush.horizontalGradient(
                                colors = listOf(mutedInk, primaryInk),
                                startX = startX,
                                endX = endX,
                            )
                        } else {
                            Brush.horizontalGradient(
                                colors = listOf(primaryInk, mutedInk),
                                startX = startX,
                                endX = endX,
                            )
                        }
                    }
                }

                clipRect(
                    left = -vPad,
                    top = top,
                    right = size.width + vPad,
                    bottom = bottom,
                ) {
                    drawText(
                        textLayoutResult = layoutResult,
                        brush = lineBrush,
                        shadow = if (filledChars > lineStart.toFloat()) activeShadow else null,
                    )
                }
            }
        }
    }
}

internal fun computeLineFilledChars(line: LyricLineUi, posMs: Long): Float {
    val len = line.text.length
    if (len == 0) return 0f
    if (line.words.isEmpty()) {
        val dur = (line.endMs - line.startMs).coerceAtLeast(520L).toFloat()
        val progress = ((posMs - line.startMs).toFloat() / dur).coerceIn(0f, 1f)
        return progress * len.toFloat()
    }
    var charAcc = 0f
    var countedLen = 0
    for (i in line.words.indices) {
        val word = line.words[i]
        val nextStart = line.words.getOrNull(i + 1)?.startMs
            ?: line.endMs.coerceAtLeast(word.startMs + 380L)
        val p = OrbiTuneLyricsParser.computeWordProgress(word, nextStart, posMs)
        charAcc += word.text.length * p
        countedLen += word.text.length
        if (p < 1f) break
    }
    if (countedLen <= 0) return 0f
    val scale = len.toFloat() / countedLen.toFloat()
    return (charAcc * scale).coerceIn(0f, len.toFloat())
}

private fun isRtlText(s: String): Boolean {
    for (ch in s) {
        val d = Character.getDirectionality(ch)
        if (d == Character.DIRECTIONALITY_RIGHT_TO_LEFT ||
            d == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
        ) {
            return true
        }
        if (d == Character.DIRECTIONALITY_LEFT_TO_RIGHT) return false
    }
    return false
}
