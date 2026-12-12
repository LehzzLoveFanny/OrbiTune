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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.orbitune.data.model.LyricLineUi
import app.orbitune.lyrics.OrbiTuneLyricsParser
import kotlin.math.roundToInt

/**
 * Renders a lyric line using the smooth 60/120Hz OrbiTune clock, allocation-free `DstOut`
 * soft karaoke edge sweep (`SweepPainter`), RTL/Indic word transitions, and expressive
 * hyphenated held-syllable per-letter animations.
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
    playbackSpeed: Float = 1.0f,
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val edgePx = with(density) { featherDp.dp.toPx() }
    val wordOffsetPx = with(density) { 7.dp.toPx() }
    val sweepPainter = remember { OrbiTuneSweepPainter(edgePx) }
    sweepPainter.updateEdgePx(edgePx)

    val rtl = remember(line.text) { isRtlText(line.text) }
    val letterPlan = remember(line.text, line.startMs, line.endMs, line.words) {
        buildOrbiTuneLetterPlan(line, line.endMs)
    }

    val latestReportedPos by rememberUpdatedState(adjustedPosMs)
    val latestSpeed by rememberUpdatedState(playbackSpeed.coerceIn(0.5f, 2.0f))

    var framePosMs by remember(line.startMs, isActive) { mutableLongStateOf(adjustedPosMs) }
    LaunchedEffect(isActive, isPlaying, line.startMs) {
        framePosMs = latestReportedPos
        if (!isActive || !isPlaying) return@LaunchedEffect
        val clock = OrbiTuneLyricsClock()
        while (true) {
            withFrameNanos { now ->
                framePosMs = clock.update(now, latestReportedPos, true, latestSpeed)
            }
        }
    }

    val effectivePosMs = if (isActive && isPlaying) framePosMs else adjustedPosMs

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
            if (!isActive || line.text.isEmpty()) {
                drawText(textLayoutResult = layoutResult, color = mutedInk)
                return@Canvas
            }

            if (letterPlan != null) {
                if (letterPlan.kind == OrbiTuneLetterKind.WORDS) {
                    drawOrbiTuneWords(
                        layout = layoutResult,
                        plan = letterPlan,
                        t = effectivePosMs,
                        fullInk = primaryInk,
                        dimInk = mutedInk,
                    )
                } else {
                    drawOrbiTuneLetters(
                        layout = layoutResult,
                        plan = letterPlan,
                        t = effectivePosMs,
                        fullInk = primaryInk,
                        dimInk = mutedInk,
                        align = textStyle.textAlign ?: TextAlign.Start,
                    )
                }
                return@Canvas
            }

            if (rtl) {
                val filled = computeLineFilledChars(line, effectivePosMs)
                with(sweepPainter) {
                    drawSwept(
                        layout = layoutResult,
                        filled = filled,
                        full = primaryInk,
                        dim = mutedInk,
                        shadow = activeShadow,
                        hardEdge = featherDp <= 5f,
                    )
                }
            } else {
                val along = computeAlongPx(
                    line = line,
                    layout = layoutResult,
                    lineEndMs = line.endMs,
                    posMs = effectivePosMs,
                    edgePx = edgePx,
                    wordOffsetPx = wordOffsetPx,
                )
                with(sweepPainter) {
                    drawAlong(
                        layout = layoutResult,
                        along = along,
                        full = primaryInk,
                        dim = mutedInk,
                        shadow = activeShadow,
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
