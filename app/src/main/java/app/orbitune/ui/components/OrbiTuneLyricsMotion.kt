package app.orbitune.ui.components

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextAlign
import app.orbitune.data.model.LyricLineUi
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * High-precision 60/120Hz lyrics clock with exponential drift correction (300 ms time constant),
 * playback-speed awareness, and instant seek jump detection.
 */
class OrbiTuneLyricsClock {
    private var shown = 0.0
    private var lastFrame = 0L
    private var started = false
    private var lastReading = Long.MIN_VALUE
    private var lastSpeed = 1f

    var jumped = false
        private set

    fun update(frameNanos: Long, reported: Long, playing: Boolean, speed: Float = 1f): Long {
        val dt = if (lastFrame == 0L) 0.0 else ((frameNanos - lastFrame) / 1_000_000.0).coerceIn(0.0, 120.0)
        lastFrame = frameNanos
        jumped = false

        fun jumpTo(v: Long): Long {
            shown = v.toDouble()
            lastReading = v
            lastSpeed = speed
            return v
        }

        if (!started) {
            started = true
            return jumpTo(reported)
        }
        if (!playing) {
            if (abs(reported - shown) > 600.0) jumped = true
            return jumpTo(reported)
        }
        if (speed != lastSpeed) {
            jumped = true
            return jumpTo(reported)
        }
        val advance = dt * speed
        val diff = reported - (shown + advance)
        if (diff >= 500.0 || diff <= -1300.0) {
            jumped = true
            return jumpTo(reported)
        }
        val correction = diff * (1.0 - exp(-dt / 300.0))
        var next = shown + (advance + correction).coerceIn(advance * 0.5, advance * 1.25).coerceAtLeast(0.0)
        if (reported == lastReading) {
            next = minOf(next, reported + 800.0)
        }
        lastReading = reported
        shown = maxOf(shown, next)
        return shown.toLong()
    }
}

/**
 * Per-frame reactive ticker driving smooth sweeps and critically-damped wave scrolls.
 */
@Stable
class OrbiTuneLyricsTicker {
    var time by mutableLongStateOf(0L)
    var frame by mutableLongStateOf(0L)
    var seeks by mutableLongStateOf(0L)
    var nowNanos: Long = System.nanoTime()
        internal set
}

@Composable
fun rememberOrbiTuneLyricsTicker(
    positionMs: Long,
    isPlaying: Boolean,
    playbackSpeed: Float,
    offsetMs: Long,
    busy: () -> Boolean,
    trackKey: Any?,
): OrbiTuneLyricsTicker {
    val ticker = remember { OrbiTuneLyricsTicker() }
    val curPos by rememberUpdatedState(positionMs)
    val curPlaying by rememberUpdatedState(isPlaying)
    val curSpeed by rememberUpdatedState(playbackSpeed.coerceIn(0.5f, 2.0f))
    val curOffset by rememberUpdatedState(offsetMs)
    val isBusy by rememberUpdatedState(busy)

    LaunchedEffect(trackKey) {
        val clock = OrbiTuneLyricsClock()
        while (true) {
            withFrameNanos { now ->
                ticker.nowNanos = now
                val smoothed = clock.update(now, curPos, curPlaying, curSpeed)
                if (clock.jumped) ticker.seeks++
                val shown = (smoothed + curOffset).coerceAtLeast(0L)
                if (shown != ticker.time) ticker.time = shown
                if (curPlaying || isBusy()) {
                    ticker.frame = now
                }
            }
            if (!curPlaying && !isBusy()) {
                delay(70L)
            }
        }
    }
    return ticker
}

/**
 * Critically damped scroll physics (`OMEGA = 9f`) with trailing cascade wave (`20ms` per row).
 */
class OrbiTuneScrollGlide {
    private val size = 6
    private val start = LongArray(size)
    private val from = FloatArray(size)
    private val vel = FloatArray(size)
    private val to = FloatArray(size)
    private var count = 0
    private var head = -1

    var manual: Float? = null
        private set

    private var lastChange = 0L

    private fun push(t: Long, x0: Float, v0: Float, target: Float) {
        head = (head + 1) % size
        start[head] = t
        from[head] = x0
        vel[head] = v0
        to[head] = target
        if (count < size) count++
        lastChange = t
    }

    private fun segmentAt(t: Long): Int {
        var idx = head
        for (k in 0 until count) {
            if (start[idx] <= t) return idx
            idx = (idx - 1 + size) % size
        }
        return idx
    }

    fun valueAt(t: Long): Float {
        manual?.let { return it }
        if (head < 0) return 0f
        val s = segmentAt(t)
        if (start[s] > t) return from[s]
        val dt = ((t - start[s]).coerceAtLeast(0L)) / 1e9f
        val c1 = from[s] - to[s]
        val c2 = vel[s] + OMEGA * c1
        return to[s] + (c1 + c2 * dt) * exp(-OMEGA * dt)
    }

    private fun velocityAt(t: Long): Float {
        if (head < 0) return 0f
        val s = segmentAt(t)
        val dt = ((t - start[s]).coerceAtLeast(0L)) / 1e9f
        val c1 = from[s] - to[s]
        val c2 = vel[s] + OMEGA * c1
        return (c2 - OMEGA * (c1 + c2 * dt)) * exp(-OMEGA * dt)
    }

    fun glideTo(target: Float, now: Long) {
        if (head >= 0 && manual == null && abs(to[head] - target) < 0.5f) return
        val m = manual
        if (m != null) {
            manual = null
            push(now, m, 0f, target)
            return
        }
        if (head < 0) {
            push(now, target, 0f, target)
            return
        }
        push(now, valueAt(now), velocityAt(now), target)
    }

    fun snapTo(target: Float, now: Long) {
        manual = null
        count = 0
        head = -1
        push(now, target, 0f, target)
    }

    fun setManual(value: Float, now: Long) {
        manual = value
        lastChange = now
    }

    fun moving(now: Long): Boolean = manual == null && head >= 0 && (now - lastChange) < SETTLE_NS

    companion object {
        const val OMEGA = 9f
        const val SETTLE_NS = 1_050_000_000L
    }
}

/**
 * Allocation-free offscreen karaoke sweep painter with `BlendMode.DstOut` soft edge feather.
 */
class OrbiTuneSweepPainter(private var edgePx: Float) {
    private val layerPaint = Paint()
    private var ltrEdge = Brush.horizontalGradient(
        0f to Color.Transparent,
        1f to Color.Black,
        startX = 0f,
        endX = edgePx.coerceAtLeast(1f),
    )
    private var rtlEdge = Brush.horizontalGradient(
        0f to Color.Black,
        1f to Color.Transparent,
        startX = 0f,
        endX = edgePx.coerceAtLeast(1f),
    )
    private var bounds = Rect.Zero

    fun updateEdgePx(newEdgePx: Float) {
        val safe = newEdgePx.coerceAtLeast(2f)
        if (abs(safe - edgePx) > 0.5f) {
            edgePx = safe
            ltrEdge = Brush.horizontalGradient(0f to Color.Transparent, 1f to Color.Black, startX = 0f, endX = safe)
            rtlEdge = Brush.horizontalGradient(0f to Color.Black, 1f to Color.Transparent, startX = 0f, endX = safe)
        }
    }

    fun DrawScope.drawAlong(
        layout: TextLayoutResult,
        along: Float,
        full: Color,
        dim: Color,
        shadow: Shadow? = null,
    ) {
        if (along <= 0f) {
            drawText(layout, color = dim)
            return
        }
        val total = sweepLength(layout, edgePx)
        if (along >= total) {
            drawText(layout, color = full, shadow = shadow)
            return
        }
        drawText(layout, color = dim)
        val w = layout.size.width.toFloat()
        val h = layout.size.height.toFloat()
        if (bounds.width != w + edgePx * 2f || bounds.height != h) {
            bounds = Rect(-edgePx, -edgePx, w + edgePx, h + edgePx)
        }
        val canvas = drawContext.canvas
        canvas.saveLayer(bounds, layerPaint)
        var cum = 0f
        for (line in 0 until layout.lineCount) {
            val left = layout.getLineLeft(line)
            val right = layout.getLineRight(line)
            val top = layout.getLineTop(line)
            val bottom = layout.getLineBottom(line)
            val len = (right - left) + edgePx
            if (along >= cum + len) {
                clipRect(left = -edgePx, top = top - edgePx * 0.25f, right = w + edgePx, bottom = bottom + edgePx * 0.25f) {
                    drawText(layout, color = full, shadow = shadow)
                }
                cum += len
                continue
            }
            val x = left + (along - cum)
            clipRect(left = -edgePx, top = top - edgePx * 0.25f, right = x, bottom = bottom + edgePx * 0.25f) {
                drawText(layout, color = full, shadow = shadow)
            }
            translate(left = x - edgePx, top = top) {
                drawRect(ltrEdge, size = Size(edgePx, bottom - top), blendMode = BlendMode.DstOut)
            }
            break
        }
        canvas.restore()
    }

    fun DrawScope.drawSwept(
        layout: TextLayoutResult,
        filled: Float,
        full: Color,
        dim: Color,
        shadow: Shadow? = null,
        hardEdge: Boolean = false,
    ) {
        val len = layout.layoutInput.text.length
        if (filled <= 0f || len == 0) {
            drawText(layout, color = dim)
            return
        }
        if (filled >= len) {
            drawText(layout, color = full, shadow = shadow)
            return
        }
        drawText(layout, color = dim)
        val w = layout.size.width.toFloat()
        val h = layout.size.height.toFloat()
        if (bounds.width != w + edgePx * 2f || bounds.height != h) {
            bounds = Rect(-edgePx, -edgePx, w + edgePx, h + edgePx)
        }
        val canvas = drawContext.canvas
        canvas.saveLayer(bounds, layerPaint)
        for (line in 0 until layout.lineCount) {
            val start = layout.getLineStart(line)
            if (filled <= start) break
            val end = layout.getLineEnd(line, visibleEnd = true)
            val top = layout.getLineTop(line)
            val bottom = layout.getLineBottom(line)
            val left = layout.getLineLeft(line)
            val right = layout.getLineRight(line)
            val rtl = layout.getParagraphDirection(start) == ResolvedTextDirection.Rtl
            val whole = filled >= end
            val x = if (whole) {
                if (rtl) left else right
            } else {
                val ci = filled.toInt().coerceIn(start, end)
                val frac = filled - ci
                val x0 = layout.getHorizontalPosition(ci, usePrimaryDirection = true)
                val x1 = if (ci + 1 >= end) (if (rtl) left else right) else layout.getHorizontalPosition(ci + 1, usePrimaryDirection = true)
                x0 + (x1 - x0) * frac
            }
            val soft = !(hardEdge || whole)
            if (!rtl) {
                clipRect(left = -edgePx, top = top - edgePx * 0.25f, right = x, bottom = bottom + edgePx * 0.25f) {
                    drawText(layout, color = full, shadow = shadow)
                }
                if (soft) {
                    translate(left = x - edgePx, top = top) {
                        drawRect(ltrEdge, size = Size(edgePx, bottom - top), blendMode = BlendMode.DstOut)
                    }
                }
            } else {
                clipRect(left = x, top = top - edgePx * 0.25f, right = w + edgePx, bottom = bottom + edgePx * 0.25f) {
                    drawText(layout, color = full, shadow = shadow)
                }
                if (soft) {
                    translate(left = x, top = top) {
                        drawRect(rtlEdge, size = Size(edgePx, bottom - top), blendMode = BlendMode.DstOut)
                    }
                }
            }
        }
        canvas.restore()
    }
}

internal fun sweepLength(layout: TextLayoutResult, edgePx: Float): Float {
    var sum = 0f
    for (line in 0 until layout.lineCount) {
        sum += (layout.getLineRight(line) - layout.getLineLeft(line)) + edgePx
    }
    return sum
}

internal fun alongOfChar(layout: TextLayoutResult, ci: Int, edgePx: Float): Float {
    val len = layout.layoutInput.text.length
    if (len == 0) return 0f
    val c = ci.coerceIn(0, len)
    val target = if (c >= len) (layout.lineCount - 1).coerceAtLeast(0) else layout.getLineForOffset(c)
    var sum = 0f
    for (line in 0 until target) {
        sum += (layout.getLineRight(line) - layout.getLineLeft(line)) + edgePx
    }
    val x = if (c >= len) layout.getLineRight(target) else layout.getHorizontalPosition(c, usePrimaryDirection = true)
    return sum + (x - layout.getLineLeft(target)).coerceAtLeast(0f)
}

/**
 * Computes exact wrapped pixel distance [0..sweepLength] for a lyric line with piecewise
 * word timings + 7dp word offsets and smooth gap bridging across spaces.
 */
internal fun computeAlongPx(
    line: LyricLineUi,
    layout: TextLayoutResult,
    lineEndMs: Long,
    posMs: Long,
    edgePx: Float,
    wordOffsetPx: Float,
): Float {
    val total = sweepLength(layout, edgePx)
    if (total <= 0f || line.text.isEmpty()) return 0f
    if (line.words.isEmpty()) {
        val dur = (lineEndMs - line.startMs).coerceAtLeast(520L).toFloat()
        val progress = ((posMs - line.startMs).toFloat() / dur).coerceIn(0f, 1f)
        return progress * total
    }
    val text = line.text
    val words = line.words
    // Map word timings to character spans sequentially along line.text
    var cursor = 0
    val spans = ArrayList<WordCharSpan>(words.size)
    for (i in words.indices) {
        val w = words[i]
        val wTrim = w.text.trim()
        val foundAt = if (wTrim.isNotEmpty()) text.indexOf(wTrim, startIndex = cursor) else -1
        val startChar = if (foundAt >= 0) foundAt else cursor.coerceAtMost(text.length)
        val endChar = if (foundAt >= 0) (foundAt + wTrim.length).coerceAtMost(text.length)
        else (startChar + w.text.length).coerceAtMost(text.length)
        cursor = endChar
        val wEnd = words.getOrNull(i + 1)?.startMs ?: lineEndMs.coerceAtLeast(w.startMs + 380L)
        if (endChar > startChar) {
            spans += WordCharSpan(startChar, endChar, w.startMs, wEnd.coerceAtLeast(w.startMs + 80L))
        }
    }
    if (spans.isEmpty()) {
        val dur = (lineEndMs - line.startMs).coerceAtLeast(520L).toFloat()
        return (((posMs - line.startMs).toFloat() / dur).coerceIn(0f, 1f)) * total
    }
    if (posMs <= spans.first().startMs) return 0f
    if (posMs >= spans.last().endMs) return total

    fun startOf(k: Int): Float =
        if (k == 0) 0f else alongOfChar(layout, spans[k].charStart, edgePx) + wordOffsetPx

    fun endOf(k: Int): Float {
        if (k == spans.lastIndex) return total
        var e = spans[k].charEnd.coerceIn(0, text.length)
        while (e > spans[k].charStart && text[e - 1].isWhitespace()) e--
        return alongOfChar(layout, e, edgePx) + wordOffsetPx
    }

    for (k in spans.indices) {
        val s = spans[k]
        if (posMs < s.startMs) {
            val prevEnd = spans[k - 1].endMs
            val a = endOf(k - 1)
            val b = startOf(k)
            val f = ((posMs - prevEnd).toFloat() / (s.startMs - prevEnd).coerceAtLeast(1L)).coerceIn(0f, 1f)
            return (a + (b - a) * f).coerceIn(0f, total)
        }
        if (posMs < s.endMs) {
            val a = startOf(k)
            val f = ((posMs - s.startMs).toFloat() / (s.endMs - s.startMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
            return (a + (endOf(k) - a) * f).coerceIn(0f, total)
        }
    }
    return total
}

private class WordCharSpan(
    val charStart: Int,
    val charEnd: Int,
    val startMs: Long,
    val endMs: Long,
)

internal enum class OrbiTuneLetterKind {
    WORDS,
    LETTERS,
}

internal class OrbiTuneLetterWord(
    val start: Int,
    val end: Int,
    val startMs: Long,
    val endMs: Long,
    val held: Boolean,
    val cuts: IntArray,
)

internal class OrbiTuneLetterLine(
    val kind: OrbiTuneLetterKind,
    val words: List<OrbiTuneLetterWord>,
)

internal fun isRtlChar(ch: Char): Boolean {
    val d = Character.getDirectionality(ch)
    return d == Character.DIRECTIONALITY_RIGHT_TO_LEFT ||
        d == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
}

internal fun isRtlText(s: String): Boolean {
    for (ch in s) {
        val d = Character.getDirectionality(ch)
        if (d == Character.DIRECTIONALITY_RIGHT_TO_LEFT ||
            d == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
        ) return true
        if (d == Character.DIRECTIONALITY_LEFT_TO_RIGHT) return false
    }
    return false
}

/**
 * Builds a word/letter animation plan when a line is RTL, Indic (joining scripts),
 * or contains hyphenated held syllables ("Oh-oh-oh", "lo-o-ove").
 */
internal fun buildOrbiTuneLetterPlan(
    line: LyricLineUi,
    lineEndMs: Long,
): OrbiTuneLetterLine? {
    val text = line.text
    if (line.isInstrumental || line.startMs < 0L || text.isBlank()) return null
    val rtl = text.any(::isRtlChar)
    val indic = text.any { it.code in 0x0900..0x0DFF }
    val words = ArrayList<OrbiTuneLetterWord>()

    val end = lineEndMs.coerceAtLeast(line.startMs + 1_200L)
    val span = (end - line.startMs).coerceAtLeast(500L)
    val tokens = Regex("\\S+").findAll(text).toList()
    if (tokens.isEmpty()) return null

    if (line.words.isNotEmpty()) {
        // Align word timings onto whole visible whitespace-delimited tokens
        var wCursor = 0
        for (m in tokens) {
            val tokenStart = m.range.first
            val tokenEnd = m.range.last + 1
            val tokenVal = m.value
            val startWordIdx = wCursor.coerceAtMost(line.words.lastIndex)
            var matchedLen = 0
            var endWordIdx = startWordIdx
            while (endWordIdx < line.words.size && matchedLen < tokenVal.length) {
                matchedLen += line.words[endWordIdx].text.trim().length.coerceAtLeast(1)
                if (matchedLen < tokenVal.length) endWordIdx++ else break
            }
            val ws = line.words[startWordIdx].startMs
            val nextStart = line.words.getOrNull(endWordIdx + 1)?.startMs ?: end
            val we = nextStart.coerceAtLeast(ws + 180L)
            wCursor = (endWordIdx + 1).coerceAtMost(line.words.lastIndex)
            val held = tokenVal.trimEnd('-').contains('-') && tokenVal.length >= 3
            words += OrbiTuneLetterWord(
                start = tokenStart,
                end = tokenEnd,
                startMs = ws,
                endMs = we,
                held = held,
                cuts = if (held) cutsAfterHyphens(tokenVal, tokenStart) else intArrayOf(tokenEnd),
            )
        }
    } else {
        val weight = tokens.sumOf { it.value.length + 1 }.coerceAtLeast(1)
        var acc = 0
        for (m in tokens) {
            val s = line.startMs + span * acc / weight
            acc += m.value.length + 1
            val e = line.startMs + span * acc / weight
            val held = m.value.trimEnd('-').contains('-') && m.value.length >= 3
            words += OrbiTuneLetterWord(
                start = m.range.first,
                end = m.range.last + 1,
                startMs = s,
                endMs = e,
                held = held,
                cuts = if (held) cutsAfterHyphens(m.value, m.range.first) else intArrayOf(m.range.last + 1),
            )
        }
    }

    if (words.isEmpty()) return null
    val kind = when {
        rtl || indic -> OrbiTuneLetterKind.WORDS
        words.any { it.held } -> OrbiTuneLetterKind.LETTERS
        else -> return null
    }
    return OrbiTuneLetterLine(kind, words)
}

private fun cutsAfterHyphens(word: String, offset: Int): IntArray {
    val out = ArrayList<Int>()
    for (i in word.indices) {
        if (word[i] == '-' && i < word.length - 1) out += offset + i + 1
    }
    out += offset + word.length
    return out.toIntArray()
}

private val wordsLayerPaint = Paint()

/**
 * RTL / Indic whole-word progressive ink fill (avoids slicing joined ligatures mid-glyph).
 */
internal fun DrawScope.drawOrbiTuneWords(
    layout: TextLayoutResult,
    plan: OrbiTuneLetterLine,
    t: Long,
    fullInk: Color,
    dimInk: Color,
) {
    val canvas = drawContext.canvas
    canvas.saveLayer(Rect(0f, 0f, size.width, layout.size.height.toFloat()), wordsLayerPaint)
    drawText(layout, color = dimInk)
    for (w in plan.words) {
        if (t < w.startMs) continue
        val p = if (t >= w.endMs) 1f
        else ((t - w.startMs).toFloat() / (w.endMs - w.startMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
        val path = layout.getPathForRange(w.start, w.end)
        clipPath(path) {
            drawRect(Color.Black, blendMode = BlendMode.Clear)
            val blended = androidx.compose.ui.graphics.lerp(dimInk, fullInk, p)
            drawText(layout, color = blended)
        }
    }
    canvas.restore()
}

private fun wordWobble(t: Long, start: Long): Float {
    val d = t - start
    return when {
        d < 0L -> 0f
        d < 125L -> d / 125f
        d < 750L -> 1f - (d - 125L) / 625f
        else -> 0f
    }
}

/**
 * Hyphenated held-syllable per-letter animation:
 * word-start wobble, per-letter fill nudge, syllable crescendo + spring settle,
 * vertical wave float, and smooth horizontal kerning shift.
 */
internal fun DrawScope.drawOrbiTuneLetters(
    layout: TextLayoutResult,
    plan: OrbiTuneLetterLine,
    t: Long,
    fullInk: Color,
    dimInk: Color,
    align: TextAlign,
) {
    val text = layout.layoutInput.text.text
    val n = text.length
    if (n == 0) return

    val sx = FloatArray(n) { 1f }
    val sy = FloatArray(n) { 1f }
    val dy = FloatArray(n)
    val fill = FloatArray(n)
    val baseColors = Array(n) { dimInk }

    for (w in plan.words) {
        val dur = (w.endMs - w.startMs).coerceAtLeast(1L)
        val wp = ((t - w.startMs).toFloat() / dur).coerceIn(0f, 1f)
        val wob = wordWobble(t, w.startMs)
        val pieces = w.cuts.size
        var pieceStart = w.start
        for (k in 0 until pieces) {
            val pieceEnd = w.cuts[k]
            val ps = w.startMs + dur * k / pieces
            val pe = w.startMs + dur * (k + 1) / pieces
            val pp = ((t - ps).toFloat() / (pe - ps).coerceAtLeast(1L)).coerceIn(0f, 1f)
            val len = (pieceEnd - pieceStart).coerceAtLeast(1)
            var extra = 0f
            if (w.held) {
                extra += 0.012f * k
                if (t in ps until pe) extra += 0.02f * (1f - pp)
                if (k == pieces - 1 && t >= ps && t < w.endMs) {
                    extra += 0.06f * (1f - exp(-3.5f * pp) * cos(5f * PI.toFloat() * pp) * (1f - pp))
                }
                if (t >= w.endMs) {
                    val q = ((t - w.endMs) / 600f).coerceIn(0f, 1f)
                    extra = (0.012f * k + 0.06f) * exp(-3.5f * q) * cos(5f * PI.toFloat() * q) * (1f - q)
                }
            }
            for (i in pieceStart until pieceEnd.coerceAtMost(n)) {
                val lp = (pp * len - (i - pieceStart)).coerceIn(0f, 1f)
                fill[i] = lp
                baseColors[i] = androidx.compose.ui.graphics.lerp(dimInk, fullInk, 0.28f * wp)
                val nudge = if (lp > 0f && lp < 1f) 0.038f * sin(PI.toFloat() * lp) * exp(-3f * lp) else 0f
                sx[i] = 1f + 0.025f * wob + 0.3f * nudge + extra
                sy[i] = 1f + 0.015f * wob + nudge + extra
                if (w.held) {
                    val fadeIn = ((t - w.startMs) / 200f).coerceIn(0f, 1f)
                    val fadeOut = ((w.endMs - t) / 200f).coerceIn(0f, 1f)
                    dy[i] = sin(t * 0.006f + i * 0.4f) * 3.24f * minOf(fadeIn, fadeOut)
                }
            }
            pieceStart = pieceEnd
        }
    }

    for (lineIdx in 0 until layout.lineCount) {
        val a = layout.getLineStart(lineIdx)
        val b = layout.getLineEnd(lineIdx, visibleEnd = true).coerceAtMost(n)
        var total = 0f
        for (i in a until b) total += layout.getBoundingBox(i).width * (sx[i] - 1f)
        var shift = when (align) {
            TextAlign.Center -> -total / 2f
            TextAlign.End, TextAlign.Right -> -total
            else -> 0f
        }
        for (i in a until b) {
            val ch = text[i]
            val box = layout.getBoundingBox(i)
            val grow = box.width * (sx[i] - 1f)
            if (ch.isWhitespace() || box.width <= 0f) {
                shift += grow
                continue
            }
            val dx = shift + grow / 2f
            withTransform({
                translate(left = dx, top = dy[i])
                scale(sx[i], sy[i], pivot = Offset(box.center.x, box.bottom))
            }) {
                val f = fill[i]
                if (f >= 1f) {
                    clipRect(box.left, box.top, box.right, box.bottom) {
                        drawText(layout, color = fullInk)
                    }
                } else {
                    clipRect(box.left, box.top, box.right, box.bottom) {
                        drawText(layout, color = baseColors[i])
                    }
                    if (f > 0f) {
                        val wdt = box.width
                        val fillX = box.left + f * 1.45f * wdt
                        val solid = fillX - 0.45f * wdt
                        if (solid > box.left) {
                            clipRect(box.left, box.top, solid.coerceAtMost(box.right), box.bottom) {
                                drawText(layout, color = fullInk)
                            }
                        }
                        val slice = 0.45f * wdt / 12f
                        for (s in 0 until 12) {
                            val x0 = solid + s * slice
                            if (x0 >= box.right) break
                            if (x0 + slice <= box.left) continue
                            val sliceAlpha = 0.96f - s * (0.92f / 11f)
                            clipRect(
                                x0.coerceAtLeast(box.left),
                                box.top,
                                (x0 + slice).coerceAtMost(box.right),
                                box.bottom,
                            ) {
                                drawText(layout, color = fullInk.copy(alpha = fullInk.alpha * sliceAlpha))
                            }
                        }
                    }
                }
            }
            shift += grow
        }
    }
}

object OrbiTuneLyricsDeviceCapabilities {
    fun animationsEnabled(context: Context): Boolean =
        try {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
        } catch (_: RuntimeException) {
            true
        }

    fun isLowRam(context: Context): Boolean =
        context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true

    fun isPowerSave(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true

    fun canBlurLyrics(context: Context): Boolean =
        Build.VERSION.SDK_INT >= 31 && !isLowRam(context) && !isPowerSave(context) && animationsEnabled(context)
}
