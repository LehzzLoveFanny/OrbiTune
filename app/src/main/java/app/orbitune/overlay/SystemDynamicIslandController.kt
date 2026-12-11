package app.orbitune.overlay

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.Log
import android.view.Choreographer
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import androidx.core.content.ContextCompat
import app.orbitune.MainActivity
import app.orbitune.R
import app.orbitune.data.model.LyricLineUi
import app.orbitune.data.model.LyricsState
import app.orbitune.i18n.AppStrings
import app.orbitune.i18n.IndonesianStrings
import app.orbitune.playback.PlaybackManager
import app.orbitune.playback.PlayerUiState
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

fun canDrawSystemOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

/**
 * Full OrbiTune system Dynamic Island overlay controller powered by closed-form physics,
 * dual-window frame handover (pill <-> card), LiquidGlass refraction, cutout avoidance,
 * interactive seekbar scrubbing, and 5-line spring-scrolled synced lyrics.
 */
class SystemDynamicIslandController(
    private val context: Context,
    private val playbackManager: PlaybackManager,
    private val configFlow: StateFlow<IslandConfig>,
    private val foregroundFlow: StateFlow<Boolean>,
    private val stringsFlow: StateFlow<AppStrings>,
    private val onSaveConfig: (suspend (IslandConfig) -> Unit)? = null,
) {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, t ->
            Log.w(TAG, "island coroutine failed", t)
            removeAll()
        },
    )
    private val wm = app.getSystemService(WindowManager::class.java)
    private val imageLoader = ImageLoader(app)

    private var started = false
    private var config = IslandConfig()
    private var geo: IslandGeometry? = null
    private val frame = IslandFrame()
    private var renderer: IslandRenderer? = null

    private var pill: IslandWindowView? = null
    private var pillParams: WindowManager.LayoutParams? = null
    private var card: IslandWindowView? = null
    private var cardParams: WindowManager.LayoutParams? = null

    private var pillHidden = false
    private var hiding = false
    private var cardWanted = false
    private var pendingLayout = false
    private var handingBack = false

    private val appear = Spring.appear()
    private val hide = Tween(320, easeIn = true)
    private val morph = Spring.morph()
    private val page = Spring.page()
    private val pageSlide = Spring.page()
    private val press = Spring.press()
    private var sheenStart = 0L

    private var latestPlayer = PlayerUiState()
    private var latestLyrics = LyricsState()
    private var latestInForeground = true
    private var latestStrings: AppStrings = IndonesianStrings

    private var dismissedFor: String? = null
    private var currentTrackId: String? = null
    private var lastLoadedArtworkUrl: String? = null
    private var reportedPosMs = 0L
    private var reportedPosAt = 0L

    // Screen measurements
    private var screenW = 0
    private var screenH = 0
    private var statusBar = 0
    private var landscape = false
    private var density = app.resources.displayMetrics.density
    private var holeX = Float.NaN
    private var holeRect: RectF? = null

    // Colours
    private var palette: CoverPalette? = null
    private var colorsFrom: IslandColors? = null
    private var colorsTo: IslandColors? = null
    private var colorsStart = 0L

    // Lyrics & artwork jobs
    private var shownLine = -1
    private var coverJob: Job? = null
    private var liquidJob: Job? = null

    // Timers & frame loop
    private val hideRunnable = Runnable { hideIsland(animated = true) }
    private val autoClose = Runnable { closeCard() }
    private var lastFrameAt = 0L
    private var looping = false
    private var delayed = false
    private var powerSave = false

    // Status texts
    private var textLoading = ""
    private var textUnsynced = ""
    private var textNone = ""

    // Liquid glass fade
    private var liquidSince = 0L
    private var liquidFadeMs = 240L
    private var liquidLight: Boolean? = null

    // Touch state
    private var downX = 0f
    private var downY = 0f
    private var moved = false
    private var longPressed = false
    private var dragging = false
    private var dragStartX = 0
    private var dragStartY = 0
    private var dragCenter: Float? = null
    private var dragTop: Float? = null
    private var pressedButton = -1
    private var scrubbing = false
    private val longPress = Runnable { safe { onLongPress() } }

    init {
        activeInstance = this
    }

    fun startObserving() {
        if (started) return
        started = true
        density = app.resources.displayMetrics.density
        renderer = IslandRenderer(density)
        readTexts()
        measureScreen()
        watchPowerSave()

        app.registerComponentCallbacks(object : ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: Configuration) {
                safe {
                    readTexts()
                    measureScreen()
                    relayout()
                    recolor(resetFade = false)
                    if (config.style == IslandStyle.LIQUID) prepareLiquid()
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onLowMemory() {}
        })

        scope.launch {
            combine(
                combine(
                    playbackManager.playerState,
                    playbackManager.lyricsState,
                    playbackManager.favoriteIds,
                ) { player, lyrics, favIds -> Triple(player, lyrics, favIds) },
                configFlow,
                foregroundFlow,
                stringsFlow,
            ) { triple, cfg, inForeground, strings ->
                OverlaySnapshot(triple.first, triple.second, triple.third, cfg, inForeground, strings)
            }.collectLatest { snap ->
                safe { onSnapshot(snap) }
            }
        }
    }

    private fun onSnapshot(snap: OverlaySnapshot) {
        val oldStyle = config.style
        val oldLiquidDeps = Triple(config.style, config.coverBlur, config.shine) to
            Pair(config.pillWidth, config.pillHeight)
        val cfgChanged = config != snap.config
        config = snap.config
        latestPlayer = snap.player
        latestLyrics = snap.lyrics
        latestStrings = snap.strings

        val wasForeground = latestInForeground
        latestInForeground = snap.inForeground

        readTexts()

        val track = snap.player.currentTrack
        val id = track?.id
        if (id != currentTrackId) {
            currentTrackId = id
            if (dismissedFor != null && dismissedFor != id) dismissedFor = null
            frame.titleUntil = SystemClock.uptimeMillis() + 3_000L
            frame.marqueeFrom = SystemClock.uptimeMillis()
            shownLine = -1
            loadCover(track?.thumbnailUrl)
        } else if (track?.thumbnailUrl != lastLoadedArtworkUrl) {
            loadCover(track?.thumbnailUrl)
        }

        val title = track?.title.orEmpty()
        val artist = track?.artist.orEmpty()
        if (title != frame.title || artist != frame.artist) {
            frame.title = title
            frame.artist = artist
            frame.titleArtist = if (artist.isEmpty()) title else "$title - $artist"
        }
        frame.hasNext = playbackManager.hasNextTrack()
        frame.isFavorite = id != null && id in snap.favoriteIds

        val playing = snap.player.isPlaying
        if (playing != frame.playing) {
            frame.playing = playing
            frame.marqueeFrom = SystemClock.uptimeMillis()
            SpinClock.setPlaying(playing)
        }

        if (!scrubbing) {
            reportedPosMs = snap.player.positionMs.coerceAtLeast(0L)
            reportedPosAt = SystemClock.uptimeMillis()
            frame.positionMs = reportedPosMs
            frame.durationMs = snap.player.durationMs.coerceAtLeast(0L)
        }

        if (cfgChanged) {
            recolor(resetFade = oldStyle != config.style)
            relayout()
            val newLiquidDeps = Triple(config.style, config.coverBlur, config.shine) to
                Pair(config.pillWidth, config.pillHeight)
            if (config.style == IslandStyle.LIQUID && newLiquidDeps != oldLiquidDeps) {
                prepareLiquid()
            }
        }

        if (snap.inForeground) {
            main.removeCallbacks(hideRunnable)
            removeAll()
            return
        }

        if (!wasForeground && !snap.inForeground) {
            main.postDelayed({ safe { evaluate() } }, 300)
        } else {
            evaluate()
        }
        kick()
    }

    private fun readTexts() {
        textLoading = runCatching { app.getString(R.string.island_lyrics_loading) }
            .getOrDefault(latestStrings.loading)
        textUnsynced = runCatching { app.getString(R.string.island_lyrics_unsynced) }
            .getOrDefault(latestStrings.lyricsUnavailable)
        textNone = runCatching { app.getString(R.string.island_lyrics_none) }
            .getOrDefault(latestStrings.lyricsUnavailable)
    }

    private fun watchPowerSave() {
        val pm = app.getSystemService(PowerManager::class.java)
        powerSave = pm?.isPowerSaveMode == true
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                powerSave = pm?.isPowerSaveMode == true
                safe { kick() }
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                app,
                receiver,
                IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
    }

    private inline fun safe(block: () -> Unit) {
        try {
            block()
        } catch (e: RuntimeException) {
            Log.w(TAG, "island failed", e)
        }
    }

    // ---- visibility evaluation -------------------------------------------------------------------

    private fun evaluate() {
        val track = latestPlayer.currentTrack
        val want = config.enabled &&
            !latestInForeground &&
            track != null &&
            dismissedFor != track.id &&
            canDrawSystemOverlays(app)

        if (!want) {
            main.removeCallbacks(hideRunnable)
            if (pill != null) hideIsland(animated = !latestInForeground)
            return
        }

        val activePlay = latestPlayer.isPlaying || latestPlayer.isBuffering
        when {
            activePlay -> {
                main.removeCallbacks(hideRunnable)
                if (pill == null || hiding) showIsland()
            }
            else -> {
                // Keep visible during quick pause or while card is open
                if (pill != null && !cardWanted) reschedule(1_500L)
            }
        }
    }

    private fun reschedule(ms: Long) {
        main.removeCallbacks(hideRunnable)
        main.postDelayed(hideRunnable, ms)
    }

    // ---- windows & geometry ----------------------------------------------------------------------

    private fun measureScreen() {
        val w = wm ?: return
        if (Build.VERSION.SDK_INT >= 30) {
            val m = w.currentWindowMetrics
            screenW = m.bounds.width()
            screenH = m.bounds.height()
            statusBar = m.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
            val cut = m.windowInsets.displayCutout
            holeRect = cut?.boundingRects
                ?.filter { it.top <= statusBar && it.width() <= screenW / 2 }
                ?.minByOrNull { it.top }
                ?.let { RectF(it) }
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            w.defaultDisplay.getRealMetrics(dm)
            screenW = dm.widthPixels
            screenH = dm.heightPixels
            @SuppressLint("DiscouragedApi", "InternalInsetResource")
            val id = app.resources.getIdentifier("status_bar_height", "dimen", "android")
            statusBar = if (id > 0) app.resources.getDimensionPixelSize(id) else (24 * density).toInt()
        }
        landscape = screenW > screenH
        holeX = holeRect?.centerX() ?: Float.NaN
    }

    private fun buildGeo(): IslandGeometry =
        IslandGeometry(config, density, screenW, screenH, statusBar, landscape, dragCenter, dragTop)

    private fun paramsFor(r: RectF, isCard: Boolean): WindowManager.LayoutParams {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        if (isCard) flags = flags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        val type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        return WindowManager.LayoutParams(
            r.width().toInt() + 1,
            r.height().toInt() + 1,
            type,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = android.view.Gravity.TOP or android.view.Gravity.START
            x = r.left.toInt()
            y = r.top.toInt()
            windowAnimations = 0
            title = if (isCard) "OrbiTune island card" else "OrbiTune island"
            if (Build.VERSION.SDK_INT >= 30) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun showIsland() {
        val w = wm ?: return
        if (screenW == 0 || screenH == 0) measureScreen()
        geo = buildGeo()
        val g = geo ?: return
        if (hiding) {
            setTouchable(pill, pillParams, true)
            appear.snap(hide.value())
        }
        hiding = false
        if (pill == null) {
            val v = IslandWindowView(app, this, isCard = false)
            val lp = paramsFor(g.pillWindow, isCard = false)
            try {
                w.addView(v, lp)
            } catch (e: RuntimeException) {
                Log.w(TAG, "pill window refused", e)
                return
            }
            pill = v
            pillParams = lp
            pillHidden = false
            appear.snap(0f)
            if (Build.VERSION.SDK_INT in 28..29) {
                v.post { safe { readCutout(v) } }
            }
        }
        appear.animateTo(1f)
        kick()
    }

    @SuppressLint("NewApi")
    private fun readCutout(v: View) {
        val cut = v.rootWindowInsets?.displayCutout ?: return
        holeRect = cut.boundingRects
            .filter { it.width() <= screenW / 2 && it.top < screenH / 4 }
            .minByOrNull { it.top }
            ?.let { RectF(it) }
        holeX = holeRect?.centerX() ?: Float.NaN
    }

    private fun hideIsland(animated: Boolean) {
        if (pill == null) return
        if (!animated) {
            removeAll()
            return
        }
        if (cardWanted || card != null) {
            closeCard()
            reschedule(700L)
            return
        }
        if (hiding) return
        hiding = true
        setTouchable(pill, pillParams, false)
        hide.run(appear.value(), 0f)
        kick()
    }

    private fun removeAll() {
        main.removeCallbacks(hideRunnable)
        main.removeCallbacks(autoClose)
        val w = wm
        card?.let { v -> runCatching { w?.removeViewImmediate(v) } }
        pill?.let { v -> runCatching { w?.removeViewImmediate(v) } }
        card = null
        pill = null
        handingBack = false
        cardWanted = false
        hiding = false
        pillHidden = false
        morph.snap(0f)
        frame.morph = 0f
        frame.lyricPage = 0f
        dragCenter = null
        dragTop = null
    }

    private fun relayout() {
        if (pill == null) return
        val now = SystemClock.uptimeMillis()
        if (morph.running(now) || appear.running(now) || hiding || card != null) {
            pendingLayout = true
            return
        }
        pendingLayout = false
        geo = buildGeo()
        val g = geo ?: return
        val w = wm ?: return
        pillParams?.let { lp ->
            val r = g.pillWindow
            lp.x = r.left.toInt()
            lp.y = r.top.toInt()
            lp.width = r.width().toInt() + 1
            lp.height = r.height().toInt() + 1
            runCatching { w.updateViewLayout(pill, lp) }
        }
        pill?.invalidate()
    }

    // ---- card open / close handover --------------------------------------------------------------

    fun openCard() {
        val w = wm ?: return
        if (pill == null || hiding || card != null) return
        geo = buildGeo()
        val g = geo ?: return
        val v = IslandWindowView(app, this, isCard = true)
        val lp = paramsFor(g.cardWindow, isCard = true)
        morph.snap(0f)
        frame.morph = 0f
        frame.lyricPage = 0f
        try {
            w.addView(v, lp)
        } catch (e: RuntimeException) {
            Log.w(TAG, "card window refused", e)
            return
        }
        card = v
        cardParams = lp
        cardWanted = true
        afterFrameDrawn(v) {
            if (card !== v) return@afterFrameDrawn
            pillHidden = true
            pill?.invalidate()
            morph.animateTo(1f)
            sheenStart = SystemClock.uptimeMillis() + 140L
            restartAutoClose(0)
            kick()
        }
        haptic(pill, HapticFeedbackConstants.CLOCK_TICK)
    }

    private fun setTouchable(v: View?, lp: WindowManager.LayoutParams?, on: Boolean) {
        if (v == null || lp == null) return
        val flags = if (on) {
            lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        } else {
            lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        if (flags == lp.flags) return
        lp.flags = flags
        runCatching { wm?.updateViewLayout(v, lp) }
    }

    fun closeCard() {
        if (card == null) return
        main.removeCallbacks(autoClose)
        setTouchable(card, cardParams, false)
        cardWanted = false
        morph.animateTo(0f)
        frame.scrub = null
        kick()
    }

    private fun finishClose() {
        val c = card ?: return
        if (handingBack) return
        handingBack = true
        val p = pill
        pillHidden = false
        page.snap(0f)
        frame.lyricPage = 0f
        if (p == null) {
            runCatching { wm?.removeViewImmediate(c) }
            card = null
            handingBack = false
            return
        }
        p.invalidate()
        afterFrameDrawn(p) {
            handingBack = false
            runCatching { wm?.removeViewImmediate(c) }
            if (card === c) card = null
            if (pendingLayout) relayout()
            evaluate()
        }
    }

    private fun afterFrameDrawn(v: View, block: () -> Unit) {
        var done = false
        val run = {
            if (!done) {
                done = true
                Choreographer.getInstance().postFrameCallback { safe { block() } }
            }
        }
        if (Build.VERSION.SDK_INT >= 29) {
            v.viewTreeObserver.registerFrameCommitCallback { run() }
        } else {
            v.postOnAnimation { v.postOnAnimation { run() } }
        }
        v.invalidate()
        main.postDelayed({ run() }, 250L)
    }

    private fun restartAutoClose(extraSeconds: Int) {
        main.removeCallbacks(autoClose)
        if (card == null || frame.scrub != null) return
        main.postDelayed(
            autoClose,
            ((config.autoClose.coerceIn(2f, 15f) + extraSeconds) * 1000).toLong(),
        )
    }

    // ---- frame loop ------------------------------------------------------------------------------

    private val frameCallback = Choreographer.FrameCallback { safe { onFrame() } }

    private val postFrame = Runnable {
        delayed = false
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    private fun kick() {
        if (delayed) {
            main.removeCallbacks(postFrame)
            delayed = false
            looping = false
        }
        if (looping) return
        looping = true
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    private fun frameIn(ms: Long) {
        looping = true
        delayed = true
        main.postDelayed(postFrame, ms)
    }

    private fun lite(): Boolean = landscape || powerSave

    private fun onFrame() {
        looping = false
        if (pill == null && card == null) return
        val now = SystemClock.uptimeMillis()
        val isLite = lite()
        frame.lite = isLite
        frame.now = now
        frame.spinDeg = SpinClock.angle(now)
        frame.holeX = holeX
        frame.appear = if (hiding) hide.value(now) else appear.value(now)
        frame.morph = morph.value(now).coerceIn(0f, 1.02f)
        frame.lyricPage = page.value(now).coerceIn(0f, 1f)
        frame.pressScale = press.value(now)
        frame.sheen = if (card != null && now >= sheenStart && now - sheenStart <= 1100) {
            (now - sheenStart) / 1100f
        } else {
            -1f
        }

        val eqTarget = if (frame.playing) 1f else 0f
        val dt = if (lastFrameAt == 0L) 16f else (now - lastFrameAt).coerceIn(0, 100).toFloat()
        lastFrameAt = now
        frame.eqLevel = if (frame.eqLevel < eqTarget) {
            (frame.eqLevel + dt / 450f).coerceAtMost(1f)
        } else {
            (frame.eqLevel - dt / 450f).coerceAtLeast(0f)
        }
        val rawBands = playbackManager.spectrumProcessor.spectrumFlow.value
        for (i in 0 until 5) {
            val idx = (i * 3).coerceAtMost(rawBands.lastIndex.coerceAtLeast(0))
            val energy = rawBands.getOrNull(idx) ?: 0f
            frame.bandLevels[i] = (0.20f + energy * 0.80f).coerceIn(0.18f, 1f)
        }
        frame.colors = currentColors(now)
        frame.liquidMix = if (frame.liquidPill == null) {
            1f
        } else {
            ((now - liquidSince).toFloat() / liquidFadeMs).coerceIn(0f, 1f)
        }
        if (frame.liquidMix >= 1f && frame.liquidOldPill != null) {
            frame.liquidOldPill = null
            frame.liquidOldCard = null
        }

        if (!scrubbing) {
            val dur = latestPlayer.durationMs.coerceAtLeast(0L)
            val basePos = reportedPosMs
            val interpolated = if (latestPlayer.isPlaying && !latestPlayer.isBuffering && reportedPosAt > 0L) {
                val delta = (now - reportedPosAt).coerceIn(0L, 400L)
                if (dur > 0L) (basePos + delta).coerceIn(0L, dur) else basePos + delta
            } else {
                basePos
            }
            frame.positionMs = interpolated
            frame.durationMs = dur
        }

        updateLyric()

        if (hiding && hide.done(now)) {
            hiding = false
            main.postDelayed({ safe { if (!appear.running() && frame.appear <= 0.01f) removeAll() } }, 80L)
            frame.appear = 0f
        }
        if (card != null && !cardWanted && !morph.running(now) && frame.morph <= 0.001f) finishClose()
        if (pendingLayout && card == null && !appear.running(now) && !hiding) relayout()

        pill?.invalidate()
        card?.invalidate()

        val moving = appear.running(now) || hiding || morph.running(now) || page.running(now) ||
            press.running(now) || frame.sheen >= 0f || frame.eqLevel != eqTarget ||
            (colorsTo != null && now - colorsStart < 450L) || frame.scrub != null ||
            now - frame.lyricSince < 160L || frame.liquidMix < 1f || pageSlide.running(now)
        val playingVisuals = frame.playing && (
            needsLyricLine() || config.content == PillContent.COVER_TITLE || hasEq() ||
                (config.spin && config.shape == CoverShape.CIRCLE) || card != null
            )

        if (moving) {
            kick()
        } else if (playingVisuals) {
            val fine = needsLyricLine() || config.content == PillContent.COVER_TITLE || card != null
            when {
                isLite -> frameIn(if (needsLyricLine()) 33L else 50L)
                fine -> kick()
                else -> frameIn(33L)
            }
        }
    }

    private fun hasEq(): Boolean = config.content == PillContent.COVER_EQ || config.content == PillContent.EQ

    internal fun drawInto(v: IslandWindowView, canvas: Canvas) {
        val g = geo ?: return
        val r = renderer ?: return
        try {
            if (v.isCard) {
                val lp = cardParams ?: return
                r.draw(canvas, g, frame, lp.x.toFloat(), lp.y.toFloat(), config.opacity / 100f)
            } else {
                if (pillHidden) return
                val lp = pillParams ?: return
                val saved = frame.morph
                frame.morph = 0f
                r.draw(canvas, g, frame, lp.x.toFloat(), lp.y.toFloat(), config.opacity / 100f)
                frame.morph = saved
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "draw failed", e)
        }
    }

    // ---- colours & cover -------------------------------------------------------------------------

    private fun appAccent(): Int = 0xFF5A9DF8.toInt()

    private fun appDark(): Boolean =
        (app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_NO

    private fun recolor(resetFade: Boolean) {
        val next = IslandColors.resolve(config, palette, appDark(), appAccent(), liquidLight)
        if (resetFade || colorsTo == null) {
            colorsFrom = next
            colorsTo = null
            frame.colors = next
            return
        }
        colorsFrom = frame.colors
        colorsTo = next
        colorsStart = SystemClock.uptimeMillis()
        kick()
    }

    private fun currentColors(now: Long): IslandColors {
        val to = colorsTo ?: return colorsFrom ?: frame.colors
        val from = colorsFrom ?: to
        val t = ((now - colorsStart) / 450f).coerceIn(0f, 1f)
        if (t >= 1f) {
            colorsFrom = to
            colorsTo = null
        }
        return IslandColors.lerp(from, to, t)
    }

    private fun loadCover(url: String?) {
        lastLoadedArtworkUrl = url
        coverJob?.cancel()
        if (url.isNullOrBlank()) {
            frame.cover = null
            palette = null
            recolor(resetFade = false)
            if (config.style == IslandStyle.LIQUID) prepareLiquid()
            pill?.invalidate()
            card?.invalidate()
            return
        }
        coverJob = scope.launch {
            val bitmap: Bitmap? = try {
                val req = ImageRequest.Builder(app)
                    .data(url)
                    .size(160)
                    .allowHardware(false)
                    .build()
                val res = imageLoader.execute(req) as? SuccessResult
                (res?.drawable as? BitmapDrawable)?.bitmap
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (url != lastLoadedArtworkUrl) return@launch
            val pal = bitmap?.let { b ->
                withContext(Dispatchers.Default) { runCatching { CoverPalette.of(b) }.getOrNull() }
            }
            frame.cover = bitmap
            palette = pal
            recolor(resetFade = false)
            if (config.style == IslandStyle.LIQUID) prepareLiquid()
            pill?.invalidate()
            card?.invalidate()
        }
    }

    private fun prepareLiquid() {
        liquidJob?.cancel()
        val cover = frame.cover
        if (screenW == 0 || screenH == 0) measureScreen()
        val g = buildGeo()
        liquidJob = scope.launch {
            delay(90L)
            val dark = appDark()
            val cfg = config
            val result = withContext(Dispatchers.Default) {
                runCatching { LiquidGlass.make(cover, g, cfg, dark) }.getOrNull()
            } ?: return@launch
            if (result.pill === frame.liquidPill && result.card === frame.liquidCard) return@launch
            val first = frame.liquidPill == null
            frame.liquidOldPill = frame.liquidPill
            frame.liquidOldCard = frame.liquidCard
            frame.liquidPill = result.pill
            frame.liquidCard = result.card
            liquidSince = SystemClock.uptimeMillis()
            liquidFadeMs = if (first) 240L else 380L
            liquidLight = result.light
            kick()
            recolor(resetFade = false)
            pill?.invalidate()
            card?.invalidate()
        }
    }

    // ---- synced lyrics ---------------------------------------------------------------------------

    private fun needsLyricLine(): Boolean = config.showLyrics && config.showsLyricLine

    private fun updateLyric() {
        val ls = latestLyrics
        val lines = ls.lines
        val hasSynced = lines.isNotEmpty()
        val hasPlain = !ls.plainFallback.isNullOrBlank()
        frame.lyricsAvailable = (hasSynced || hasPlain) && config.showLyrics && config.layout == CardLayout.CARD

        if (!hasSynced || !config.showLyrics) {
            frame.lyric = null
            frame.pageStatus = when {
                ls.isLoading -> textLoading
                hasPlain -> textUnsynced
                else -> textNone
            }
            for (k in 0 until 5) frame.pageLines[k] = null
            return
        }

        frame.pageStatus = null
        val t = frame.positionMs
        var i = ls.activeLineIndex.takeIf { it in lines.indices } ?: -1
        if (i < 0) {
            // Keep the last sung line briefly up to 3s during short breaks
            for (idx in lines.indices.reversed()) {
                if (lines[idx].startMs <= t) {
                    val endEst = lines.getOrNull(idx + 1)?.startMs ?: (lines[idx].startMs + 4200L)
                    if (t - endEst < 3_000L) i = idx
                    break
                }
            }
        }

        val line = if (i >= 0) lines[i] else null
        val text = line?.text
        if (text != frame.lyric) {
            frame.prevLyric = frame.lyric
            frame.lyricSince = frame.now
            frame.lyric = text
        }
        if (i >= 0 && line != null) {
            frame.lyricFill = computeFilledChars(line, lines, i, t, ls.activeWordIndex)
        } else {
            frame.lyricFill = 0f
        }

        val anchor = if (i >= 0) i else lines.indexOfLast { it.startMs <= t }.coerceAtLeast(0)
        if (anchor != shownLine) {
            if (shownLine >= 0 && anchor >= 0) {
                frame.pageShift = 1f
                pageSlide.snap(1f)
                pageSlide.animateTo(0f)
            }
            shownLine = anchor
        }
        frame.pageShift = pageSlide.value()
        for (k in 0 until 5) {
            val idx = anchor + k - 2
            frame.pageLines[k] = if (idx in lines.indices) lines[idx].text else null
        }
    }

    private fun computeFilledChars(
        line: LyricLineUi,
        allLines: List<LyricLineUi>,
        lineIndex: Int,
        posMs: Long,
        activeWordIndex: Int,
    ): Float {
        if (line.words.isNotEmpty()) {
            var chars = 0f
            line.words.forEachIndexed { wIdx, w ->
                val len = w.text.length
                val wEnd = allLines.getOrNull(lineIndex + 1)?.startMs
                    ?.let { minOf(w.startMs + 800L, it) }
                    ?: (w.startMs + 600L)
                val nextWStart = line.words.getOrNull(wIdx + 1)?.startMs ?: wEnd
                chars += when {
                    posMs >= nextWStart || wIdx < activeWordIndex -> len.toFloat()
                    wIdx == activeWordIndex || (posMs >= w.startMs && posMs < nextWStart) -> {
                        val span = (nextWStart - w.startMs).coerceAtLeast(180L).toFloat()
                        (((posMs - w.startMs).coerceAtLeast(0L) / span).coerceIn(0.1f, 1f)) * len
                    }
                    else -> 0f
                }
            }
            return chars.coerceIn(0f, line.text.length.toFloat())
        }
        val nextStart = allLines.getOrNull(lineIndex + 1)?.startMs ?: (line.startMs + 4200L)
        val spanMs = (nextStart - line.startMs).coerceIn(800L, 9000L)
        val frac = ((posMs - line.startMs).toFloat() / spanMs.toFloat()).coerceIn(0.06f, 1f)
        return line.text.length * frac
    }

    // ---- touch handling --------------------------------------------------------------------------

    private fun slop(): Float = ViewConfiguration.get(app).scaledTouchSlop.toFloat()

    internal fun onTouch(v: IslandWindowView, e: MotionEvent): Boolean {
        try {
            return if (v.isCard) cardTouch(v, e) else pillTouch(v, e)
        } catch (ex: RuntimeException) {
            Log.w(TAG, "touch failed", ex)
            return false
        }
    }

    private fun pillTouch(v: IslandWindowView, e: MotionEvent): Boolean {
        if (hiding || pillHidden) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.rawX
                downY = e.rawY
                moved = false
                longPressed = false
                dragging = false
                main.postDelayed(longPress, ViewConfiguration.getLongPressTimeout().toLong())
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = e.rawX - downX
                val dy = e.rawY - downY
                if (!moved && (abs(dx) > slop() || abs(dy) > slop())) {
                    moved = true
                    if (!longPressed) main.removeCallbacks(longPress)
                    if (longPressed && config.longPress == LongPressAction.DRAG) {
                        dragging = true
                        dragStartX = pillParams?.x ?: 0
                        dragStartY = pillParams?.y ?: 0
                    }
                }
                if (dragging) {
                    val lp = pillParams ?: return true
                    val g = geo ?: return true
                    lp.x = (dragStartX + dx).toInt()
                        .coerceIn(-(g.pillMargin + g.flare).toInt(), max(0, screenW - lp.width + (g.pillMargin + g.flare).toInt()))
                    lp.y = if (config.attached) 0 else (dragStartY + dy).toInt().coerceIn(0, max(0, screenH - lp.height))
                    dragCenter = lp.x + g.pillMargin + g.flare + g.pillW / 2f
                    dragTop = lp.y + g.pillMargin
                    geo = buildGeo()
                    runCatching { wm?.updateViewLayout(v, lp) }
                }
            }
            MotionEvent.ACTION_UP -> {
                main.removeCallbacks(longPress)
                val dx = e.rawX - downX
                val dy = e.rawY - downY
                when {
                    dragging -> savePosition()
                    longPressed -> {}
                    moved && -dy >= app.resources.displayMetrics.density * 20 && abs(dy) > abs(dx) ->
                        dismissUntilNextSong()
                    moved && abs(dx) >= app.resources.displayMetrics.density * 32 && abs(dx) > abs(dy) * 1.25f -> {
                        haptic(v, HapticFeedbackConstants.VIRTUAL_KEY)
                        if (dx < 0f) playbackManager.skipNext() else playbackManager.skipPrevious()
                    }
                    !moved -> onPillTap(v)
                }
                dragging = false
            }
            MotionEvent.ACTION_CANCEL -> {
                main.removeCallbacks(longPress)
                if (dragging) savePosition()
                dragging = false
            }
        }
        return true
    }

    private fun onLongPress() {
        longPressed = true
        haptic(pill, HapticFeedbackConstants.LONG_PRESS)
        if (config.longPress == LongPressAction.HIDE) dismissUntilNextSong()
    }

    private fun onPillTap(v: View) {
        when (config.tap) {
            TapAction.EXPAND -> openCard()
            TapAction.OPEN_APP -> openApp()
            TapAction.PLAY_PAUSE -> {
                haptic(v, HapticFeedbackConstants.VIRTUAL_KEY)
                playbackManager.togglePlayPause()
            }
        }
    }

    private fun dismissUntilNextSong() {
        dismissedFor = latestPlayer.currentTrack?.id
        hideIsland(animated = true)
    }

    private fun savePosition() {
        val g = geo ?: return
        val lp = pillParams ?: return
        val left = lp.x + g.pillMargin + g.flare
        val free = (screenW - g.pillW).coerceAtLeast(1f)
        var fraction = ((left - g.dp(config.shift)) / (free / 2f) - 1f).coerceIn(-1f, 1f)
        if (abs(fraction) < 0.04f) fraction = 0f
        val distance = ((lp.y + g.pillMargin - statusBar) / density).coerceIn(-60f, 700f).roundToInt().toFloat()
        val updated = if (landscape) {
            config.copy(
                landX = fraction,
                landDistance = if (!config.attached) distance else config.landDistance,
            )
        } else {
            config.copy(
                x = fraction,
                distance = if (!config.attached) distance else config.distance,
            )
        }
        scope.launch {
            onSaveConfig?.invoke(updated)
            dragCenter = null
            dragTop = null
        }
    }

    private fun cardTouch(v: IslandWindowView, e: MotionEvent): Boolean {
        val g = geo ?: return false
        val r = renderer ?: return false
        if (!cardWanted) return false
        val x = e.rawX
        val y = e.rawY
        when (e.actionMasked) {
            MotionEvent.ACTION_OUTSIDE -> {
                closeCard()
                return true
            }
            MotionEvent.ACTION_DOWN -> {
                downX = x
                downY = y
                moved = false
                scrubbing = false
                pressedButton = -1
                restartAutoClose(0)
                if (!g.card.contains(x, y)) {
                    closeCard()
                    return true
                }
                if (frame.lyricPage < 0.5f) {
                    when {
                        r.hitProgress.contains(x, y) && frame.durationMs > 0 -> {
                            scrubbing = true
                            frame.scrub = ((x - r.hitProgress.left) / r.hitProgress.width()).coerceIn(0f, 1f)
                            main.removeCallbacks(autoClose)
                        }
                        r.hitPrev.contains(x, y) -> pressedButton = 0
                        r.hitPlay.contains(x, y) -> pressedButton = 1
                        r.hitNext.contains(x, y) -> pressedButton = 2
                        r.hitLyrics.contains(x, y) -> pressedButton = 3
                        r.hitFavorite.contains(x, y) -> pressedButton = 4
                    }
                } else if (r.hitLyrics.contains(x, y)) {
                    pressedButton = 3
                }
                if (pressedButton >= 0) {
                    frame.pressedButton = pressedButton
                    press.snap(1f)
                    press.animateTo(0.82f)
                }
                kick()
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = x - downX
                val dy = y - downY
                if (!moved && (abs(dx) > slop() || abs(dy) > slop())) moved = true
                if (scrubbing) {
                    frame.scrub = ((x - r.hitProgress.left) / r.hitProgress.width()).coerceIn(0f, 1f)
                    kick()
                }
            }
            MotionEvent.ACTION_UP -> {
                val dx = x - downX
                val dy = y - downY
                val button = pressedButton
                pressedButton = -1
                if (button >= 0) press.animateTo(1f)
                when {
                    scrubbing -> {
                        frame.scrub?.let { frac ->
                            val target = (frac * frame.durationMs).toLong()
                            reportedPosMs = target
                            reportedPosAt = SystemClock.uptimeMillis()
                            playbackManager.seekTo(target)
                        }
                        frame.scrub = null
                        scrubbing = false
                        restartAutoClose(2)
                    }
                    moved && -dy > abs(dx) * 1.2f && -dy >= density * 20 -> closeCard()
                    !moved && button == 0 -> {
                        haptic(v, HapticFeedbackConstants.VIRTUAL_KEY)
                        playbackManager.skipPrevious()
                        restartAutoClose(2)
                    }
                    !moved && button == 1 -> {
                        haptic(v, HapticFeedbackConstants.VIRTUAL_KEY)
                        playbackManager.togglePlayPause()
                        restartAutoClose(2)
                    }
                    !moved && button == 2 -> {
                        haptic(v, HapticFeedbackConstants.VIRTUAL_KEY)
                        playbackManager.skipNext()
                        restartAutoClose(2)
                    }
                    !moved && button == 3 -> {
                        page.animateTo(if (page.target > 0.5f) 0f else 1f)
                        restartAutoClose(2)
                    }
                    !moved && button == 4 -> {
                        haptic(v, HapticFeedbackConstants.VIRTUAL_KEY)
                        playbackManager.toggleCurrentFavorite()
                        restartAutoClose(2)
                    }
                    !moved && frame.lyricPage > 0.5f -> {
                        page.animateTo(0f)
                        restartAutoClose(2)
                    }
                    !moved && r.hitInfo.contains(x, y) -> {
                        openApp()
                        closeCard()
                    }
                    else -> restartAutoClose(0)
                }
                kick()
            }
            MotionEvent.ACTION_CANCEL -> {
                frame.scrub = null
                scrubbing = false
                pressedButton = -1
                press.animateTo(1f)
                restartAutoClose(0)
            }
        }
        return true
    }

    private fun openApp() {
        runCatching {
            val intent = Intent(app, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            app.startActivity(intent)
        }.onFailure {
            Log.w(TAG, "could not open OrbiTune", it)
        }
    }

    private fun haptic(v: View?, kind: Int) {
        if (!config.haptics) return
        v?.performHapticFeedback(kind)
    }

    private data class OverlaySnapshot(
        val player: PlayerUiState,
        val lyrics: LyricsState,
        val favoriteIds: Set<String>,
        val config: IslandConfig,
        val inForeground: Boolean,
        val strings: AppStrings,
    )

    companion object {
        private const val TAG = "OrbiTuneIsland"

        @Volatile
        private var activeInstance: SystemDynamicIslandController? = null

        fun cameraHole(context: Context): RectF? {
            activeInstance?.holeRect?.let { return it }
            val wm = context.getSystemService(WindowManager::class.java) ?: return null
            if (Build.VERSION.SDK_INT >= 30) {
                val m = wm.currentWindowMetrics
                val sw = m.bounds.width()
                val sb = m.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
                val cut = m.windowInsets.displayCutout
                return cut?.boundingRects
                    ?.filter { it.top <= sb && it.width() <= sw / 2 }
                    ?.minByOrNull { it.top }
                    ?.let { RectF(it) }
            }
            return null
        }

        fun screenSize(context: Context): Pair<Int, Int> {
            activeInstance?.let {
                if (it.screenW > 0 && it.screenH > 0) return it.screenW to it.screenH
            }
            val wm = context.getSystemService(WindowManager::class.java)
            if (wm != null && Build.VERSION.SDK_INT >= 30) {
                val b = wm.currentWindowMetrics.bounds
                return b.width() to b.height()
            }
            val dm = context.resources.displayMetrics
            return dm.widthPixels to dm.heightPixels
        }

        @SuppressLint("DiscouragedApi", "InternalInsetResource")
        fun statusBarHeight(context: Context): Int {
            activeInstance?.let {
                if (it.statusBar > 0) return it.statusBar
            }
            val wm = context.getSystemService(WindowManager::class.java)
            if (wm != null && Build.VERSION.SDK_INT >= 30) {
                val sb = wm.currentWindowMetrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
                if (sb > 0) return sb
            }
            val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
            return if (id > 0) context.resources.getDimensionPixelSize(id) else (24f * context.resources.displayMetrics.density).toInt()
        }
    }
}

@SuppressLint("ViewConstructor")
internal class IslandWindowView(
    context: Context,
    private val controller: SystemDynamicIslandController,
    val isCard: Boolean,
) : View(context) {
    init {
        setWillNotDraw(false)
        setLayerType(LAYER_TYPE_HARDWARE, null)
    }

    override fun onDraw(canvas: Canvas) {
        controller.drawInto(this, canvas)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean = controller.onTouch(this, event)
}
