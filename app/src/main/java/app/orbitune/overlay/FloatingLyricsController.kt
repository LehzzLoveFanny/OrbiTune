package app.orbitune.overlay

import android.annotation.SuppressLint
import android.content.ComponentCallbacks
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.PixelFormat
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.DisplayMetrics
import android.util.Log
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import app.orbitune.data.model.FloatingLyricsAlign
import app.orbitune.data.model.FloatingLyricsBgStyle
import app.orbitune.data.model.FloatingLyricsConfig
import app.orbitune.data.model.LyricsState
import app.orbitune.playback.PlaybackManager
import app.orbitune.playback.PlayerUiState
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Independent Dynamic Island-style Floating Lyrics overlay window.
 * Lyrics-only, draggable across screen with lock-position touch pass-through (`FLAG_NOT_TOUCHABLE`),
 * and fully customizable styling/typography/alignment.
 */
class FloatingLyricsController(
    private val context: Context,
    private val playbackManager: PlaybackManager,
    private val configFlow: StateFlow<FloatingLyricsConfig>,
    private val foregroundFlow: StateFlow<Boolean>,
    private val onSaveConfig: (suspend (FloatingLyricsConfig) -> Unit)? = null,
) {
    private val app = context.applicationContext
    private val wm = app.getSystemService(WindowManager::class.java)
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, t ->
            Log.w(TAG, "floating lyrics coroutine failed", t)
            detachOverlay()
        },
    )

    private var started = false
    private var config = FloatingLyricsConfig()
    private var latestPlayer = PlayerUiState()
    private var latestLyrics = LyricsState()
    private var latestInForeground = true

    private var overlayView: FloatingLyricsView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var screenW = 1080
    private var screenH = 2400
    private var observeJob: Job? = null
    private var saveJob: Job? = null

    private val configListener = object : ComponentCallbacks {
        override fun onConfigurationChanged(newConfig: Configuration) {
            refreshScreenMetrics()
            repositionWindow()
        }

        override fun onLowMemory() = Unit
    }

    fun startObserving() {
        if (started) return
        started = true
        refreshScreenMetrics()
        app.registerComponentCallbacks(configListener)
        observeJob = scope.launch {
            combine(
                configFlow,
                playbackManager.playerState,
                playbackManager.lyricsState,
                foregroundFlow,
            ) { cfg, player, lyrics, inFg ->
                QuadState(cfg, player, lyrics, inFg)
            }.collectLatest { state ->
                val cfgChanged = config != state.config
                config = state.config
                latestPlayer = state.player
                latestLyrics = state.lyrics
                latestInForeground = state.inForeground
                syncWindowVisibility(cfgChanged)
            }
        }
    }

    fun release() {
        if (!started) return
        started = false
        observeJob?.cancel()
        saveJob?.cancel()
        runCatching { app.unregisterComponentCallbacks(configListener) }
        detachOverlay()
    }

    private fun shouldShow(): Boolean {
        if (!config.enabled) return false
        if (!canDrawSystemOverlays(app)) return false
        if (latestPlayer.currentTrack == null) return false
        if (!config.showInsideApp && latestInForeground) return false
        return true
    }

    private fun syncWindowVisibility(cfgChanged: Boolean) {
        if (!shouldShow()) {
            detachOverlay()
            return
        }
        refreshScreenMetrics()
        val view = overlayView ?: FloatingLyricsView(app).also { created ->
            overlayView = created
            attachWindow(created)
        }
        view.updateContent(
            cfg = config,
            player = latestPlayer,
            lyrics = latestLyrics,
        )
        if (cfgChanged) {
            updateWindowFlagsAndPosition(view)
        }
    }

    private fun attachWindow(view: FloatingLyricsView) {
        val density = app.resources.displayMetrics.density
        val widthPx = (config.maxWidthDp.coerceIn(180, 380) * density).roundToInt()
            .coerceAtMost((screenW * 0.94f).roundToInt())
        val heightPx = view.measureDesiredHeight(widthPx)
        val xPx = computeWindowX(widthPx)
        val yPx = computeWindowY(heightPx)

        val params = WindowManager.LayoutParams(
            widthPx,
            heightPx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            buildWindowFlags(config.locked),
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = xPx
            y = yPx
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        layoutParams = params
        runCatching {
            wm?.addView(view, params)
        }.onFailure {
            Log.w(TAG, "Failed adding floating lyrics overlay", it)
            overlayView = null
            layoutParams = null
        }
    }

    private fun updateWindowFlagsAndPosition(view: FloatingLyricsView) {
        val params = layoutParams ?: return
        val density = app.resources.displayMetrics.density
        val widthPx = (config.maxWidthDp.coerceIn(180, 380) * density).roundToInt()
            .coerceAtMost((screenW * 0.94f).roundToInt())
        val heightPx = view.measureDesiredHeight(widthPx)
        params.width = widthPx
        params.height = heightPx
        params.flags = buildWindowFlags(config.locked)
        params.x = computeWindowX(widthPx)
        params.y = computeWindowY(heightPx)
        runCatching {
            if (view.isAttachedToWindow) {
                wm?.updateViewLayout(view, params)
            }
        }
    }

    private fun repositionWindow() {
        val view = overlayView ?: return
        updateWindowFlagsAndPosition(view)
    }

    private fun detachOverlay() {
        val view = overlayView ?: return
        overlayView = null
        layoutParams = null
        runCatching {
            if (view.isAttachedToWindow) {
                wm?.removeViewImmediate(view)
            }
        }
    }

    private fun buildWindowFlags(locked: Boolean): Int {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (locked) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        return flags
    }

    private fun computeWindowX(widthPx: Int): Int {
        val maxLeft = (screenW - widthPx).coerceAtLeast(0)
        return (config.posXFraction.coerceIn(0f, 1f) * maxLeft).roundToInt()
    }

    private fun computeWindowY(heightPx: Int): Int {
        val minTop = dp(24f).roundToInt()
        val maxTop = (screenH - heightPx - dp(24f).roundToInt()).coerceAtLeast(minTop)
        return minTop + (config.posYFraction.coerceIn(0f, 1f) * (maxTop - minTop)).roundToInt()
    }

    private fun refreshScreenMetrics() {
        val windowManager = wm ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            screenW = bounds.width().coerceAtLeast(360)
            screenH = bounds.height().coerceAtLeast(640)
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay?.getRealMetrics(dm)
            if (dm.widthPixels > 0) screenW = dm.widthPixels
            if (dm.heightPixels > 0) screenH = dm.heightPixels
        }
    }

    private fun persistPosition(xPx: Int, yPx: Int, widthPx: Int, heightPx: Int) {
        val maxLeft = (screenW - widthPx).coerceAtLeast(1)
        val minTop = dp(24f).roundToInt()
        val spanY = (screenH - heightPx - dp(24f).roundToInt() - minTop).coerceAtLeast(1)
        val normX = (xPx.toFloat() / maxLeft.toFloat()).coerceIn(0f, 1f)
        val normY = ((yPx - minTop).toFloat() / spanY.toFloat()).coerceIn(0f, 1f)
        val updated = config.copy(posXFraction = normX, posYFraction = normY)
        config = updated
        saveJob?.cancel()
        saveJob = scope.launch {
            onSaveConfig?.invoke(updated)
        }
    }

    private fun dp(value: Float): Float = value * app.resources.displayMetrics.density

    private inner class FloatingLyricsView(context: Context) : View(context) {
        private var currentCfg = FloatingLyricsConfig()
        private var mainLineText: String = "♪"
        private var romanText: String? = null
        private var translationText: String? = null
        private var nextLineText: String? = null
        private var isDragging = false

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        private val mainPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val secondaryPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        private val nextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

        private val bgRect = RectF()
        private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        private var downRawX = 0f
        private var downRawY = 0f
        private var startWinX = 0
        private var startWinY = 0
        private var dragThresholdMet = false

        private var mainLayout: StaticLayout? = null
        private var subLayout: StaticLayout? = null
        private var nextLayout: StaticLayout? = null
        private var lastMeasuredWidth = 0

        fun updateContent(
            cfg: FloatingLyricsConfig,
            player: PlayerUiState,
            lyrics: LyricsState,
        ) {
            val activeIdx = lyrics.activeLineIndex
            val activeLine = lyrics.lines.getOrNull(activeIdx)
            val nextLine = lyrics.lines.getOrNull(activeIdx + 1)

            val resolvedMain = when {
                activeLine != null && activeLine.text.isNotBlank() -> activeLine.text
                lyrics.lines.isNotEmpty() -> lyrics.lines.first().text.ifBlank { "♪ ${player.currentTrack?.title.orEmpty()}" }
                !lyrics.plainFallback.isNullOrBlank() ->
                    lyrics.plainFallback.lineSequence().firstOrNull { it.isNotBlank() }?.trim()
                        ?: "♪ ${player.currentTrack?.title.orEmpty()}"
                else -> "♪  ${player.currentTrack?.title.orEmpty()}"
            }
            val resolvedRoman = if (cfg.showRomanization) {
                activeLine?.romanizedText?.takeIf { it.isNotBlank() }
            } else null
            val resolvedTrans = if (cfg.showTranslation) {
                activeLine?.translatedText?.takeIf { it.isNotBlank() }
            } else null
            val resolvedNext = if (cfg.showNextLine) {
                nextLine?.text?.takeIf { it.isNotBlank() && it != resolvedMain }
            } else null

            val contentChanged = currentCfg != cfg ||
                mainLineText != resolvedMain ||
                romanText != resolvedRoman ||
                translationText != resolvedTrans ||
                nextLineText != resolvedNext

            currentCfg = cfg
            mainLineText = resolvedMain
            romanText = resolvedRoman
            translationText = resolvedTrans
            nextLineText = resolvedNext

            if (contentChanged) {
                rebuildLayouts((width).takeIf { it > 0 } ?: (cfg.maxWidthDp * resources.displayMetrics.density).roundToInt())
                val lp = layoutParams
                if (lp != null && isAttachedToWindow) {
                    val desiredH = measureDesiredHeight(lp.width)
                    if (abs(desiredH - lp.height) > dp(4f)) {
                        lp.height = desiredH
                        runCatching { wm?.updateViewLayout(this, lp) }
                    }
                }
                invalidate()
            }
        }

        fun measureDesiredHeight(totalWidthPx: Int): Int {
            rebuildLayouts(totalWidthPx)
            val padV = dp(12f)
            val mainH = mainLayout?.height ?: dp(22f).roundToInt()
            val subH = subLayout?.let { it.height + dp(4f).roundToInt() } ?: 0
            val nextH = nextLayout?.let { it.height + dp(5f).roundToInt() } ?: 0
            return (padV * 2f + mainH + subH + nextH).roundToInt().coerceAtLeast(dp(48f).roundToInt())
        }

        private fun rebuildLayouts(totalWidthPx: Int) {
            val scale = currentCfg.fontScale.coerceIn(0.75f, 1.5f)
            val sp = resources.displayMetrics.scaledDensity
            val density = resources.displayMetrics.density
            val padH = 16f * density
            val textWidth = (totalWidthPx - (padH * 2f).roundToInt()).coerceAtLeast((80f * density).roundToInt())
            lastMeasuredWidth = totalWidthPx

            val textAlign = when (currentCfg.align) {
                FloatingLyricsAlign.LEFT -> Layout.Alignment.ALIGN_NORMAL
                FloatingLyricsAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
                FloatingLyricsAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
            }

            mainPaint.textSize = 15f * scale * sp
            mainPaint.color = currentCfg.textColorArgb.toInt()
            mainLayout = StaticLayout.Builder
                .obtain(mainLineText, 0, mainLineText.length, mainPaint, textWidth)
                .setAlignment(textAlign)
                .setLineSpacing(0f, 1.12f)
                .setMaxLines(2)
                .build()

            val subCombined = listOfNotNull(romanText, translationText).joinToString("\n")
            if (subCombined.isNotBlank()) {
                secondaryPaint.textSize = 11.5f * scale * sp
                secondaryPaint.color = currentCfg.accentColorArgb.toInt()
                subLayout = StaticLayout.Builder
                    .obtain(subCombined, 0, subCombined.length, secondaryPaint, textWidth)
                    .setAlignment(textAlign)
                    .setLineSpacing(0f, 1.08f)
                    .setMaxLines(2)
                    .build()
            } else {
                subLayout = null
            }

            val nextTxt = nextLineText
            if (!nextTxt.isNullOrBlank()) {
                nextPaint.textSize = 11.5f * scale * sp
                nextPaint.color = withAlpha(currentCfg.textColorArgb.toInt(), 0.56f)
                nextLayout = StaticLayout.Builder
                    .obtain(nextTxt, 0, nextTxt.length, nextPaint, textWidth)
                    .setAlignment(textAlign)
                    .setLineSpacing(0f, 1.08f)
                    .setMaxLines(1)
                    .build()
            } else {
                nextLayout = null
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            if (lastMeasuredWidth != width) {
                rebuildLayouts(width)
            }

            val corner = minOf(dp(22f), h * 0.45f)
            val inset = dp(2f)
            bgRect.set(inset, inset, w - inset, h - inset)

            val opacityFrac = (currentCfg.opacity.coerceIn(0, 100) / 100f)
            val baseBgColor = when (currentCfg.bgStyle) {
                FloatingLyricsBgStyle.DARK_GLASS -> Color.argb((opacityFrac * 225f).roundToInt(), 16, 18, 24)
                FloatingLyricsBgStyle.LIGHT_GLASS -> Color.argb((opacityFrac * 230f).roundToInt(), 248, 250, 255)
                FloatingLyricsBgStyle.ULTRA_CLEAR -> Color.argb((opacityFrac * 82f).roundToInt(), 18, 22, 30)
                FloatingLyricsBgStyle.ACCENT_TINT -> blendColors(
                    Color.rgb(18, 20, 28),
                    currentCfg.accentColorArgb.toInt(),
                    0.34f,
                    (opacityFrac * 228f).roundToInt(),
                )
            }

            bgPaint.color = baseBgColor
            canvas.drawRoundRect(bgRect, corner, corner, bgPaint)

            // Liquid Glass top specular sheen
            if (opacityFrac > 0.05f || isDragging) {
                sheenPaint.shader = LinearGradient(
                    bgRect.left,
                    bgRect.top,
                    bgRect.left,
                    bgRect.bottom,
                    intArrayOf(
                        Color.argb((46 * opacityFrac).roundToInt().coerceIn(8, 56), 255, 255, 255),
                        Color.argb(0, 255, 255, 255),
                    ),
                    null,
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRoundRect(bgRect, corner, corner, sheenPaint)

                borderPaint.strokeWidth = dp(if (isDragging) 1.6f else 1f)
                borderPaint.color = if (isDragging) {
                    withAlpha(currentCfg.accentColorArgb.toInt(), 0.9f)
                } else {
                    when (currentCfg.bgStyle) {
                        FloatingLyricsBgStyle.LIGHT_GLASS -> Color.argb((70 * opacityFrac).roundToInt(), 255, 255, 255)
                        else -> Color.argb((68 * opacityFrac).roundToInt().coerceAtLeast(18), 255, 255, 255)
                    }
                }
                canvas.drawRoundRect(bgRect, corner, corner, borderPaint)
            }

            // Subtle accent beat dot on top-left when unlocked & dragging
            if (!currentCfg.locked && isDragging) {
                dotPaint.color = currentCfg.accentColorArgb.toInt()
                canvas.drawCircle(bgRect.left + dp(12f), bgRect.top + dp(12f), dp(3f), dotPaint)
            }

            val padH = dp(16f)
            var cursorY = dp(12f)

            mainLayout?.let { layout ->
                canvas.save()
                canvas.translate(padH, cursorY)
                layout.draw(canvas)
                canvas.restore()
                cursorY += layout.height
            }
            subLayout?.let { layout ->
                cursorY += dp(4f)
                canvas.save()
                canvas.translate(padH, cursorY)
                layout.draw(canvas)
                canvas.restore()
                cursorY += layout.height
            }
            nextLayout?.let { layout ->
                cursorY += dp(5f)
                canvas.save()
                canvas.translate(padH, cursorY)
                layout.draw(canvas)
                canvas.restore()
            }
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (currentCfg.locked) return false
            val lp = this@FloatingLyricsController.layoutParams ?: return false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startWinX = lp.x
                    startWinY = lp.y
                    dragThresholdMet = false
                    isDragging = true
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!dragThresholdMet && max(abs(dx), abs(dy)) > touchSlop) {
                        dragThresholdMet = true
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                    if (dragThresholdMet) {
                        val maxLeft = (screenW - lp.width).coerceAtLeast(0)
                        val minTop = dp(24f).roundToInt()
                        val maxTop = (screenH - lp.height - dp(24f).roundToInt()).coerceAtLeast(minTop)
                        lp.x = (startWinX + dx).roundToInt().coerceIn(0, maxLeft)
                        lp.y = (startWinY + dy).roundToInt().coerceIn(minTop, maxTop)
                        runCatching { wm?.updateViewLayout(this, lp) }
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isDragging = false
                    invalidate()
                    if (dragThresholdMet) {
                        persistPosition(lp.x, lp.y, lp.width, lp.height)
                    }
                    return true
                }
            }
            return super.onTouchEvent(event)
        }
    }

    private fun withAlpha(color: Int, fraction: Float): Int {
        val alpha = ((Color.alpha(color) * fraction).roundToInt()).coerceIn(0, 255)
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    }

    private fun blendColors(c1: Int, c2: Int, ratio: Float, alpha: Int): Int {
        val inv = 1f - ratio
        val r = (Color.red(c1) * inv + Color.red(c2) * ratio).roundToInt().coerceIn(0, 255)
        val g = (Color.green(c1) * inv + Color.green(c2) * ratio).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(c1) * inv + Color.blue(c2) * ratio).roundToInt().coerceIn(0, 255)
        return Color.argb(alpha.coerceIn(0, 255), r, g, b)
    }

    private data class QuadState(
        val config: FloatingLyricsConfig,
        val player: PlayerUiState,
        val lyrics: LyricsState,
        val inForeground: Boolean,
    )

    companion object {
        private const val TAG = "FloatingLyricsOverlay"
    }
}
